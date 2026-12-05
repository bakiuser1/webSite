package com.website.ai.controller;

import com.website.ai.dto.AttachmentVO;
import com.website.ai.dto.ChatRequest;
import com.website.ai.dto.ConversationCreateRequest;
import com.website.ai.dto.ConversationVO;
import com.website.ai.dto.GenerateFileRequest;
import com.website.ai.dto.MessageVO;
import com.website.ai.service.ChatService;
import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.util.List;

/**
 * 聊天接口：会话管理、SSE 流式对话、文件生成。
 */
@RestController
@RequestMapping("/api/v1/ai")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/conversations")
    public Result<ConversationVO> createConversation(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                     @Valid @RequestBody ConversationCreateRequest request) {
        return Result.ok(chatService.createConversation(requireUser(userId), request));
    }

    @GetMapping("/conversations")
    public Result<List<ConversationVO>> listConversations(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(chatService.listConversations(requireUser(userId)));
    }

    @GetMapping("/conversations/{id}/messages")
    public Result<List<MessageVO>> messages(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                            @PathVariable("id") Long id) {
        return Result.ok(chatService.getMessages(requireUser(userId), id));
    }

    @DeleteMapping("/conversations/{id}")
    public Result<Void> deleteConversation(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                           @PathVariable("id") Long id) {
        chatService.deleteConversation(requireUser(userId), id);
        return Result.ok();
    }

    /** SSE 流式对话 */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                             @Valid @RequestBody ChatRequest request) {
        Long uid = requireUser(userId);
        SseEmitter emitter = new SseEmitter(0L);
        StringBuilder full = new StringBuilder();
        Flux<String> flux = chatService.stream(uid, request);

        flux.subscribe(
                chunk -> {
                    full.append(chunk);
                    try {
                        emitter.send(SseEmitter.event().data(chunk));
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                },
                emitter::completeWithError,
                () -> {
                    try {
                        chatService.saveAssistantMessage(uid, request.conversationId(), full.toString());
                        emitter.send(SseEmitter.event().name("done").data(""));
                        emitter.complete();
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                }
        );
        return emitter;
    }

    /** 生成可下载文件 */
    @PostMapping("/generate-file")
    public Result<AttachmentVO> generateFile(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                             @Valid @RequestBody GenerateFileRequest request) {
        return Result.ok(chatService.generateFile(requireUser(userId), request));
    }

    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
