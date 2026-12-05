package com.website.ai.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.Refresh;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.ExistsRequest;
import com.website.ai.dto.ReindexResultVO;
import com.website.ai.entity.AiConversation;
import com.website.ai.entity.AiMessage;
import com.website.ai.repository.AiConversationRepository;
import com.website.ai.repository.AiMessageRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 会话检索索引：一个会话对应 ES 里的一个文档，索引名见 search.index-name。
 *
 * 约定：
 * - MySQL 是唯一权威数据源。文档每次都从 MySQL 整体重建后写回，不读旧文档做追加，
 *   所以索引里的内容出错时，下一次写入或一次重建就能自动纠正。
 * - 所有 ES 操作都只在「失败时记日志」的层面影响主流程：写入走下面的单线程异步队列，
 *   调用方不会因为 ES 不可用而失败或变慢。
 * - 同一会话的多次写入靠单线程队列保证先后顺序。
 */
@Service
public class ConversationIndexService {

    private static final Logger log = LoggerFactory.getLogger(ConversationIndexService.class);

    /** 同一类失败最短打印间隔，避免 ES 掉线时刷屏 */
    private static final long FAILURE_LOG_INTERVAL_MS = 60_000L;

    private final ElasticsearchClient client;
    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final String indexName;

    /** 索引是否已确认存在。只在索引线程里读写 */
    private boolean ready;
    private volatile long lastFailureLogAt;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "es-conversation-index");
        t.setDaemon(true);
        return t;
    });

    public ConversationIndexService(ElasticsearchClient client,
                                    AiConversationRepository conversationRepository,
                                    AiMessageRepository messageRepository,
                                    @Value("${search.index-name}") String indexName) {
        this.client = client;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.indexName = indexName;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        // 启动时只确认索引存在；ES 没起也不阻断启动，之后每次写入前会再试
        submit("ensureIndex", () -> { ensureIndex(); return null; });
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }

    // ===== 对外：供聊天流程调用（异步，不抛异常） =====

    /** 把一个会话的当前内容写入索引。会话已被删除时，顺手清掉索引里的残留文档 */
    public void indexAsync(Long conversationId) {
        submit("index", () -> { indexConversation(conversationId); return null; });
    }

    /** 删除会话后移除索引文档 */
    public void deleteAsync(Long conversationId) {
        submit("delete", () -> { deleteDocument(conversationId); return null; });
    }

    // ===== 对外：重建（同步等待，失败抛业务异常） =====

    /**
     * 只重建当前用户自己的会话：先清掉该用户在索引里的全部文档，再从 MySQL 全量重扫。
     * 系统没有管理员体系，不提供全局重建。
     */
    public ReindexResultVO reindex(Long userId) {
        List<AiConversation> conversations = conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        Future<Integer> future = executor.submit(() -> {
            if (!ensureIndex()) {
                return -1;
            }
            client.deleteByQuery(q -> q
                    .index(indexName)
                    .query(z -> z.term(t -> t.field("user_id").value(FieldValue.of(userId))))
                    .refresh(true));
            int indexed = 0;
            for (AiConversation c : conversations) {
                if (indexConversation(c.getId())) {
                    indexed++;
                }
            }
            // 上面的清空是立即生效的，新写入却要等下一次刷新才可检索。
            // 重建接口返回后用户会马上搜索，所以这里强制刷新，不留空窗期。
            client.indices().refresh(r -> r.index(indexName));
            return indexed;
        });
        int indexed;
        try {
            indexed = future.get(2, TimeUnit.MINUTES);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new BizException(ResultCode.SYSTEM_ERROR.getCode(), "重建索引超时，请稍后重试");
        } catch (ExecutionException e) {
            logFailure("reindex", e.getCause());
            throw new BizException(ResultCode.SYSTEM_ERROR.getCode(), "搜索引擎不可用");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BizException(ResultCode.SYSTEM_ERROR);
        }
        if (indexed < 0) {
            throw new BizException(ResultCode.SYSTEM_ERROR.getCode(), "搜索引擎不可用");
        }
        return new ReindexResultVO(conversations.size(), indexed);
    }

    // ===== 内部：以下方法都只在索引线程里执行 =====

    private boolean indexConversation(Long conversationId) {
        try {
            AiConversation c = conversationRepository.findById(conversationId).orElse(null);
            if (c == null) {
                deleteDocument(conversationId);
                return true;
            }
            List<AiMessage> messages = messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId);
            client.index(i -> i.index(indexName).id(String.valueOf(conversationId)).document(toDocument(c, messages)));
            return true;
        } catch (Exception e) {
            logFailure("index conversation " + conversationId, e);
            return false;
        }
    }

    private void deleteDocument(Long conversationId) throws Exception {
        // 文档本就不存在时 ES 返回 not_found，不抛异常
        client.delete(d -> d.index(indexName).id(String.valueOf(conversationId)).refresh(Refresh.False));
    }

    private boolean ensureIndex() {
        if (ready) {
            return true;
        }
        try {
            boolean exists = client.indices().exists(ExistsRequest.of(e -> e.index(indexName))).value();
            if (!exists) {
                client.indices().create(CreateIndexRequest.of(c -> c
                        .index(indexName)
                        // 单节点：副本数必须是 0，否则分片永远分配不下去，集群状态一直是 yellow
                        .settings(s -> s.numberOfShards("1").numberOfReplicas("0"))
                        .mappings(m -> m
                                .properties("conversation_id", p -> p.long_(v -> v))
                                // 每次查询都按它过滤，保证跨用户不可见
                                .properties("user_id", p -> p.long_(v -> v))
                                // 写入时最细切分，查询时粗切分：召回高、噪声低
                                .properties("title", p -> p.text(t -> t.analyzer("ik_max_word").searchAnalyzer("ik_smart")))
                                .properties("model_config_id", p -> p.long_(v -> v))
                                .properties("created_at", p -> p.date(v -> v))
                                .properties("updated_at", p -> p.date(v -> v))
                                .properties("message_count", p -> p.integer(v -> v))
                                .properties("all_content", p -> p.text(t -> t.analyzer("ik_max_word").searchAnalyzer("ik_smart"))))));
                log.info("ES 索引 {} 已创建，title / all_content 使用 ik 分词", indexName);
            }
            ready = true;
            return true;
        } catch (Exception e) {
            logFailure("ensureIndex", e);
            return false;
        }
    }

    private Map<String, Object> toDocument(AiConversation c, List<AiMessage> messages) {
        StringBuilder content = new StringBuilder();
        for (AiMessage m : messages) {
            if (!content.isEmpty()) {
                content.append('\n');
            }
            content.append(m.getContent());
        }
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("conversation_id", c.getId());
        doc.put("user_id", c.getUserId());
        doc.put("title", c.getTitle());
        doc.put("model_config_id", c.getModelConfigId());
        doc.put("created_at", c.getCreatedAt().toString());
        doc.put("updated_at", c.getUpdatedAt().toString());
        doc.put("message_count", messages.size());
        doc.put("all_content", content.toString());
        return doc;
    }

    private void submit(String action, Callable<?> task) {
        try {
            executor.submit(() -> {
                try {
                    task.call();
                } catch (Exception e) {
                    logFailure(action, e);
                }
            });
        } catch (RejectedExecutionException e) {
            // 服务正在关闭，放弃这次索引写入；下次重建会补上
        }
    }

    private void logFailure(String action, Throwable e) {
        long now = System.currentTimeMillis();
        if (now - lastFailureLogAt < FAILURE_LOG_INTERVAL_MS) {
            return;
        }
        lastFailureLogAt = now;
        // 堆栈里只有 ES 的连接或响应信息，不涉及 API Key
        log.warn("ES 索引操作失败，已跳过（{}）；一分钟内同类失败不再重复提示", action, e);
    }
}
