package com.website.ai.agentlab.service;

import com.website.ai.dto.ModelCredential;
import com.website.ai.service.ChatModelFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;

/**
 * 为一次 Agent Lab 运行创建隔离的 ChatClient。
 * 凭据只在服务端内存中使用，运行记录只保留模型名称和参数。
 */
@Service
public class AgentChatClientFactory {

    private final ChatModelFactory chatModelFactory;

    public AgentChatClientFactory(ChatModelFactory chatModelFactory) {
        this.chatModelFactory = chatModelFactory;
    }

    public ChatClient create(ModelCredential credential, double temperature, int maxTokens) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(credential.modelName())
                .temperature(temperature)
                .maxTokens(maxTokens)
                .build();
        return ChatClient.builder(chatModelFactory.create(credential, temperature))
                .defaultOptions(options)
                .build();
    }
}
