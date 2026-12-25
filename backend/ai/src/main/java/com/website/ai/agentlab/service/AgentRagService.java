package com.website.ai.agentlab.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

/** Agent Lab 的最小 RAG 教学链路：文档切分、Embedding、SimpleVectorStore 和相似度检索。 */
@Service
public class AgentRagService {

    private static final List<Document> SOURCE_DOCUMENTS = List.of(
            new Document("Spring AI 的 ChatClient 是面向应用的高层调用入口。它负责组装 system、user、messages、tools 和 advisors。"),
            new Document("结构化输出可以使用 call().entity(RouteDecision.class)，让模型结果转换为 Java record，避免在业务代码中解析字符串。"),
            new Document("MessageChatMemoryAdvisor 会在模型调用前注入会话消息，并在模型响应后把本轮消息写回 ChatMemory。"),
            new Document("RAG 链路通常包含 Document、TokenTextSplitter、EmbeddingModel、VectorStore、SearchRequest 和检索上下文。"),
            new Document("Tool Calling 中模型只提出工具请求，应用必须校验权限，再由 ToolCallback 执行实际 Java 方法。"));

    private final SimpleVectorStore vectorStore;
    private final TokenTextSplitter textSplitter = TokenTextSplitter.builder()
            .withChunkSize(240)
            .withMinChunkSizeChars(80)
            .withMinChunkLengthToEmbed(20)
            .withMaxNumChunks(32)
            .withKeepSeparator(true)
            .build();

    public AgentRagService(EmbeddingModel embeddingModel) {
        this.vectorStore = SimpleVectorStore.builder(embeddingModel).build();
        this.vectorStore.add(textSplitter.split(SOURCE_DOCUMENTS));
    }

    public List<Document> retrieve(String query, int topK) {
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return vectorStore.similaritySearch(SearchRequest.builder()
                .query(query)
                .topK(Math.max(1, Math.min(topK, 8)))
                .similarityThresholdAll()
                .build());
    }
}
