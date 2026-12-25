package com.website.ai.agentlab.service;

import com.website.ai.dto.ModelCredential;
import com.website.ai.service.ChatModelFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.InMemoryChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;

/**
 * 为一次 Agent Lab 运行创建隔离的 ChatClient。
 * 凭据只在服务端内存中使用，运行记录只保留模型名称和参数。
 */
@Service
public class AgentChatClientFactory {

    private final ChatModelFactory chatModelFactory;
    private final ChatMemory chatMemory = MessageWindowChatMemory.builder()
            .chatMemoryRepository(new InMemoryChatMemoryRepository())
            .maxMessages(12)
            .build();

    public AgentChatClientFactory(ChatModelFactory chatModelFactory) {
        this.chatModelFactory = chatModelFactory;
    }

    public ChatClient create(ModelCredential credential, double temperature, int maxTokens) {
        return create(credential, temperature, maxTokens, null);
    }

    public ChatClient create(ModelCredential credential, double temperature, int maxTokens,
                             String conversationId) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(credential.modelName())
                .temperature(temperature)
                .maxTokens(maxTokens)
                .build();
        ChatClient.Builder builder = ChatClient.builder(chatModelFactory.create(credential, temperature))
                .defaultOptions(options)
                ;
        if (conversationId != null && !conversationId.isBlank()) {
            builder.defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory)
                    .conversationId(conversationId)
                    .build());
        }
        return builder.build();
    }

    public int memoryMessageCount(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return 0;
        }
        return chatMemory.get(conversationId).size();
    }
}
