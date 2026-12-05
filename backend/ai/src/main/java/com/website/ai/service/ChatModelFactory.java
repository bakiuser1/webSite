package com.website.ai.service;

import com.website.ai.dto.ModelCredential;
import org.springframework.ai.model.SimpleApiKey;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Service;

/**
 * 按凭据动态构建模型客户端。聊天与笔记提炼共用，不做全局单例。
 */
@Service
public class ChatModelFactory {

    public OpenAiChatModel create(ModelCredential cred) {
        return create(cred, 0.7);
    }

    public OpenAiChatModel create(ModelCredential cred, double temperature) {
        OpenAiApi api = OpenAiApi.builder()
                .baseUrl(cred.baseUrl())
                .apiKey(new SimpleApiKey(cred.apiKey()))
                .build();
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(cred.modelName())
                .temperature(temperature)
                .build();
        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(options)
                .build();
    }
}
