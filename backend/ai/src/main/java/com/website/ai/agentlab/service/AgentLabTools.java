package com.website.ai.agentlab.service;

import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AgentLabTools {
    private final AgentRagService ragService;

    public AgentLabTools(AgentRagService ragService) {
        this.ragService = ragService;
    }

    @Tool(name = "searchSpringAiLesson", description = "在 Agent Lab 内置 Spring AI 课程文档中检索与问题相关的片段")
    public String searchSpringAiLesson(@ToolParam(description = "要检索的课程问题") String query) {
        List<Document> documents = ragService.retrieve(query, 3);
        return documents.stream().map(Document::getText)
                .reduce((left, right) -> left + "\n---\n" + right)
                .orElse("没有找到匹配的 Spring AI 课程片段");
    }
}
