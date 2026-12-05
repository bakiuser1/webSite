package com.website.ai.service;

import com.website.ai.dto.AttachmentVO;
import com.website.ai.dto.ChatRequest;
import com.website.ai.dto.ConversationCreateRequest;
import com.website.ai.dto.ConversationVO;
import com.website.ai.dto.GenerateFileRequest;
import com.website.ai.dto.MessageVO;
import com.website.ai.dto.ModelCredential;
import com.website.ai.entity.AiAttachment;
import com.website.ai.entity.AiConversation;
import com.website.ai.entity.AiMessage;
import com.website.ai.repository.AiAttachmentRepository;
import com.website.ai.repository.AiConversationRepository;
import com.website.ai.repository.AiMessageRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import reactor.core.publisher.Flux;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 聊天服务：会话管理、流式对话、文件生成。
 * 模型客户端按请求动态构建（用该用户该模型的解密后凭据），不做全局单例。
 * 会话内容变化后同步更新检索索引（见 ConversationIndexService）。
 */
@Service
public class ChatService {

    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final AiAttachmentRepository attachmentRepository;
    private final ModelConfigService modelConfigService;
    private final ObjectStorageService storage;
    private final ConversationIndexService indexService;
    private final ChatModelFactory modelFactory;

    public ChatService(AiConversationRepository conversationRepository,
                       AiMessageRepository messageRepository,
                       AiAttachmentRepository attachmentRepository,
                       ModelConfigService modelConfigService,
                       ObjectStorageService storage,
                       ConversationIndexService indexService,
                       ChatModelFactory modelFactory) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.attachmentRepository = attachmentRepository;
        this.modelConfigService = modelConfigService;
        this.storage = storage;
        this.indexService = indexService;
        this.modelFactory = modelFactory;
    }

    // ===== 会话 =====

    public ConversationVO createConversation(Long userId, ConversationCreateRequest req) {
        AiConversation c = new AiConversation();
        c.setUserId(userId);
        c.setTitle(req.title().trim());
        c.setModelConfigId(req.modelConfigId());
        conversationRepository.save(c);
        indexAfterCommit(c.getId());
        return toVO(c);
    }

    public List<ConversationVO> listConversations(Long userId) {
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream().map(this::toVO).toList();
    }

    public List<MessageVO> getMessages(Long userId, Long conversationId) {
        conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        return messageRepository.findByConversationIdOrderByCreatedAtAsc(conversationId).stream()
                .map(m -> new MessageVO(m.getRole(), m.getContent(), m.getCreatedAt()))
                .toList();
    }

    // 删消息、删附件、删会话必须同成功同失败：派生删除方法也要求在事务内执行
    @Transactional
    public void deleteConversation(Long userId, Long id) {
        AiConversation c = conversationRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        messageRepository.deleteByConversationId(id);
        attachmentRepository.findByConversationIdOrderByIdAsc(id).forEach(attachmentRepository::delete);
        conversationRepository.delete(c);
        deleteFromIndexAfterCommit(id);
    }

    // ===== 流式聊天 =====

    // 用户消息与附件挂靠要一起落库；本方法只负责落库并返回 Flux，真正的模型调用发生在事务提交之后
    @Transactional
    public Flux<String> stream(Long userId, ChatRequest req) {
        conversationRepository.findByIdAndUserId(req.conversationId(), userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        ModelCredential cred = modelConfigService.resolve(userId, req.modelConfigId());

        List<AiMessage> history = messageRepository.findByConversationIdOrderByCreatedAtAsc(req.conversationId());
        List<AiAttachment> attachments = req.attachmentIds() == null || req.attachmentIds().isEmpty()
                ? List.of()
                : attachmentRepository.findAllById(req.attachmentIds());

        // 拼接消息列表
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(systemPrompt(attachments)));
        for (AiMessage m : history) {
            if (AiMessage.ROLE_USER.equals(m.getRole())) {
                messages.add(new UserMessage(m.getContent()));
            } else {
                messages.add(new AssistantMessage(m.getContent()));
            }
        }
        messages.add(new UserMessage(req.content()));

        // 保存用户消息
        AiMessage userMsg = new AiMessage();
        userMsg.setConversationId(req.conversationId());
        userMsg.setRole(AiMessage.ROLE_USER);
        userMsg.setContent(req.content());
        messageRepository.save(userMsg);

        // 附件挂到这条用户消息上
        for (AiAttachment a : attachments) {
            a.setMessageId(userMsg.getId());
            attachmentRepository.save(a);
        }
        indexAfterCommit(req.conversationId());

        OpenAiChatModel model = buildModel(cred);
        return model.stream(new Prompt(messages))
                .map(r -> {
                    String t = r.getResult().getOutput().getText();
                    return t == null ? "" : t;
                });
    }

    public void saveAssistantMessage(Long userId, Long conversationId, String content) {
        conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        AiMessage m = new AiMessage();
        m.setConversationId(conversationId);
        m.setRole(AiMessage.ROLE_ASSISTANT);
        m.setContent(content);
        messageRepository.save(m);
        indexAfterCommit(conversationId);
    }

    // ===== 生成文件 =====

    public AttachmentVO generateFile(Long userId, GenerateFileRequest req) {
        conversationRepository.findByIdAndUserId(req.conversationId(), userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
        ModelCredential cred = modelConfigService.resolve(userId, req.modelConfigId());
        OpenAiChatModel model = buildModel(cred);

        String prompt = "请生成文件「" + req.filename() + "」的完整内容，需求：" + req.prompt()
                + "。只输出文件正文本身，不要任何解释、前后缀或代码块标记。";
        String content = model.call(new Prompt(new UserMessage(prompt)))
                .getResult().getOutput().getText();

        if (content == null || content.isBlank()) {
            throw new BizException(ResultCode.SYSTEM_ERROR.getCode(), "生成文件内容为空");
        }

        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        String objectName = "gen/" + UUID.randomUUID() + "-" + sanitize(req.filename());
        String url = storage.upload(objectName, new ByteArrayInputStream(bytes), bytes.length, "application/octet-stream");

        AiAttachment a = new AiAttachment();
        a.setUserId(userId);
        a.setConversationId(req.conversationId());
        a.setFileName(sanitize(req.filename()));
        a.setObjectName(objectName);
        a.setFileUrl(url);
        a.setFileSize((long) bytes.length);
        a.setContentType("application/octet-stream");
        a.setKind(AiAttachment.KIND_GENERATED);
        attachmentRepository.save(a);
        return new AttachmentVO(a.getId(), a.getFileName(), a.getFileUrl(), a.getFileSize(), a.getContentType(), a.getKind());
    }

    // ===== 检索索引 =====

    /**
     * 索引线程是从 MySQL 重新读会话内容再写入 ES 的，必须等事务提交之后再触发，
     * 否则会读到还没提交的消息，写进索引的就是旧内容。没有事务时立即执行。
     */
    private void indexAfterCommit(Long conversationId) {
        afterCommit(() -> indexService.indexAsync(conversationId));
    }

    private void deleteFromIndexAfterCommit(Long conversationId) {
        afterCommit(() -> indexService.deleteAsync(conversationId));
    }

    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    // ===== 内部 =====

    private OpenAiChatModel buildModel(ModelCredential cred) {
        return modelFactory.create(cred, 0.7);
    }

    private String systemPrompt(List<AiAttachment> attachments) {
        if (attachments.isEmpty()) {
            return "你是网站内的智能助手，请用中文简洁、准确地回答用户问题。";
        }
        StringBuilder sb = new StringBuilder("你是网站内的智能助手。用户本次上传了以下附件：\n");
        for (AiAttachment a : attachments) {
            sb.append("- ").append(a.getFileName())
                    .append("（").append(a.getFileSize()).append(" 字节，")
                    .append(a.getContentType()).append("）\n");
        }
        sb.append("请在回答时结合附件信息。");
        return sb.toString();
    }

    private String sanitize(String name) {
        return name == null ? "file" : name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private ConversationVO toVO(AiConversation c) {
        return new ConversationVO(c.getId(), c.getTitle(), c.getModelConfigId(), c.getUpdatedAt());
    }
}
