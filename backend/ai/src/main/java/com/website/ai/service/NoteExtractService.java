package com.website.ai.service;

import com.website.ai.dto.ExtractRequest;
import com.website.ai.dto.ExtractResultVO;
import com.website.ai.dto.ModelCredential;
import com.website.ai.entity.AiConversation;
import com.website.ai.entity.AiMessage;
import com.website.ai.entity.Note;
import com.website.ai.repository.AiConversationRepository;
import com.website.ai.repository.AiMessageRepository;
import com.website.common.exception.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 把用户自己的对话记录提炼成一篇 Markdown 笔记。
 *
 * 结果只是草稿，不落库：由用户预览修改后，再通过保存笔记的接口写入。
 * 调模型失败或没有可用模型时，退回把对话原文拼接起来，并在结果的 mode 里说明。
 */
@Service
public class NoteExtractService {

    private static final Logger log = LoggerFactory.getLogger(NoteExtractService.class);

    private static final String MODE_AI = Note.SOURCE_EXTRACT;
    private static final String MODE_CONCAT = Note.SOURCE_CONCAT;

    /** 单个对话送进模型的字符上限，防止一次请求过大 */
    private static final int MAX_CHARS_PER_CONVERSATION = 12000;

    private static final String PROMPT = """
            下面是我和 AI 助手的对话记录。请把它们整理成一篇 Markdown 学习笔记。

            要求：
            1. 第一行是一级标题，格式为「# 标题」，概括这段对话的主题。
            2. 正文提炼要点、结论和需要记住的易错点；有价值的代码、命令或配置用代码块原样保留。
            3. 只使用对话里出现过的信息，不要补充对话之外的内容。
            4. 直接输出笔记本身，不要任何前言、说明或代码块包裹。

            对话记录：
            """;

    /** 部分模型会把思考内容包在 response 标签里输出，这不是笔记内容 */
    private static final Pattern THINK_TAGS = Pattern.compile("</?response>");
    private static final Pattern THINK_BLOCK = Pattern.compile("<think>.*?</think>", Pattern.DOTALL);
    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.+?)\\s*$");

    private final AiConversationRepository conversationRepository;
    private final AiMessageRepository messageRepository;
    private final ModelConfigService modelConfigService;
    private final ChatModelFactory modelFactory;

    public NoteExtractService(AiConversationRepository conversationRepository,
                              AiMessageRepository messageRepository,
                              ModelConfigService modelConfigService,
                              ChatModelFactory modelFactory) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.modelConfigService = modelConfigService;
        this.modelFactory = modelFactory;
    }

    public ExtractResultVO extract(Long userId, ExtractRequest req) {
        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(req.conversationIds()));
        Map<Long, AiConversation> conversations = new LinkedHashMap<>();
        Map<Long, List<AiMessage>> messages = new LinkedHashMap<>();
        for (Long id : ids) {
            AiConversation c = conversationRepository.findByIdAndUserId(id, userId)
                    .orElseThrow(() -> new BizException(40400, "所选对话不存在或无权访问"));
            conversations.put(id, c);
            messages.put(id, messageRepository.findByConversationIdOrderByCreatedAtAsc(id));
        }

        // 指定了模型就用指定的，不存在时直接报错；没指定时取第一个可用的
        ModelCredential cred = req.modelConfigId() != null
                ? modelConfigService.resolve(userId, req.modelConfigId())
                : modelConfigService.resolveFirstEnabled(userId);
        if (cred == null) {
            return concatResult(conversations, messages, ids);
        }

        try {
            String raw = modelFactory.create(cred, 0.3)
                    .call(new Prompt(new UserMessage(PROMPT + transcript(conversations, messages, ids))))
                    .getResult().getOutput().getText();
            ExtractResultVO result = parse(raw == null ? "" : raw, ids);
            if (result != null) {
                return result;
            }
            log.warn("对话提炼结果无法解析，退回原文拼接");
        } catch (Exception e) {
            // 只记异常类名：异常信息里可能带着请求相关的细节
            log.warn("对话提炼失败（{}），退回原文拼接", e.getClass().getSimpleName());
        }
        return concatResult(conversations, messages, ids);
    }

    // ===== 拼接（降级方案） =====

    private ExtractResultVO concatResult(Map<Long, AiConversation> conversations,
                                         Map<Long, List<AiMessage>> messages, List<Long> ids) {
        return new ExtractResultVO(
                concatTitle(conversations, ids),
                transcript(conversations, messages, ids),
                MODE_CONCAT,
                ids);
    }

    /** 一段对话直接用它的标题；多段对话用第一段的标题加数量 */
    private String concatTitle(Map<Long, AiConversation> conversations, List<Long> ids) {
        String first = conversations.get(ids.get(0)).getTitle();
        return ids.size() == 1 ? first : first + " 等 " + ids.size() + " 个对话";
    }

    /** 按「## 会话标题 + 用户/助手消息」的顺序拼成 Markdown，超长的单段对话只保留开头部分 */
    private String transcript(Map<Long, AiConversation> conversations,
                              Map<Long, List<AiMessage>> messages, List<Long> ids) {
        StringBuilder sb = new StringBuilder();
        for (Long id : ids) {
            AiConversation c = conversations.get(id);
            int start = sb.length();
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append("## ").append(c.getTitle()).append('\n');
            for (AiMessage m : messages.get(id)) {
                sb.append(AiMessage.ROLE_USER.equals(m.getRole()) ? "**用户**：" : "**助手**：")
                        .append(m.getContent()).append("\n\n");
                if (sb.length() - start > MAX_CHARS_PER_CONVERSATION) {
                    sb.append("（本段对话过长，后面的内容已省略）\n");
                    break;
                }
            }
        }
        return sb.toString().trim();
    }

    // ===== 解析模型输出 =====

    /** 第一行是「# 标题」则拆出标题和正文；否则把第一段非空文字当标题。内容为空时返回 null */
    private ExtractResultVO parse(String raw, List<Long> ids) {
        String text = THINK_BLOCK.matcher(THINK_TAGS.matcher(raw).replaceAll("")).replaceAll("").trim();
        if (text.isEmpty()) {
            return null;
        }
        String[] lines = text.split("\\R", 2);
        java.util.regex.Matcher m = HEADING.matcher(lines[0].trim());
        if (m.matches()) {
            // 有的模型会在标题后多吐一个字面的「/n」，不是正文内容
            String body = lines.length > 1 ? lines[1].trim().replaceFirst("^(/n|\\\\n)+", "") : "";
            return new ExtractResultVO(m.group(1), body.isEmpty() ? text : body, MODE_AI, ids);
        }
        String firstLine = lines[0].trim().replaceAll("^#{1,6}\\s*", "");
        String title = firstLine.length() <= 60 ? firstLine : "对话笔记";
        return new ExtractResultVO(title, text, MODE_AI, ids);
    }
}
