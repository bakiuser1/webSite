package com.website.ai.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.website.ai.dto.NoteDetailVO;
import com.website.ai.dto.NoteMoveRequest;
import com.website.ai.dto.NoteSaveRequest;
import com.website.ai.dto.NoteVO;
import com.website.ai.entity.AiConversation;
import com.website.ai.entity.Note;
import com.website.ai.repository.AiConversationRepository;
import com.website.ai.repository.NoteRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 笔记服务：增删改查、按分组过滤、批量移动。所有操作都限定在当前用户自己的数据上。
 */
@Service
public class NoteService {

    private static final Set<String> SOURCE_TYPES = Set.of(Note.SOURCE_MANUAL, Note.SOURCE_EXTRACT, Note.SOURCE_CONCAT);
    private static final TypeReference<List<Long>> ID_LIST = new TypeReference<>() {
    };

    private final NoteRepository noteRepository;
    private final NoteGroupService groupService;
    private final AiConversationRepository conversationRepository;
    private final ObjectMapper objectMapper;

    public NoteService(NoteRepository noteRepository,
                       NoteGroupService groupService,
                       AiConversationRepository conversationRepository,
                       ObjectMapper objectMapper) {
        this.noteRepository = noteRepository;
        this.groupService = groupService;
        this.conversationRepository = conversationRepository;
        this.objectMapper = objectMapper;
    }

    // ===== 查询 =====

    /** ungrouped 为 true 时只取未分组；否则 groupId 非空时取该分组；都没有时取全部 */
    public List<NoteVO> list(Long userId, Long groupId, boolean ungrouped) {
        List<Note> notes;
        if (ungrouped) {
            notes = noteRepository.findByUserIdAndGroupIdIsNullOrderByUpdatedAtDesc(userId);
        } else if (groupId != null) {
            groupService.requireOwn(userId, groupId);
            notes = noteRepository.findByUserIdAndGroupIdOrderByUpdatedAtDesc(userId, groupId);
        } else {
            notes = noteRepository.findByUserIdOrderByUpdatedAtDesc(userId);
        }
        List<NoteVO> result = new ArrayList<>(notes.size());
        for (Note n : notes) {
            result.add(new NoteVO(n.getId(), n.getGroupId(), n.getTitle(), n.getSourceType(),
                    parseIds(n.getSourceJson()), n.getCreatedAt(), n.getUpdatedAt()));
        }
        return result;
    }

    public NoteDetailVO get(Long userId, Long id) {
        return toDetail(requireOwn(userId, id));
    }

    // ===== 写入 =====

    public NoteDetailVO create(Long userId, NoteSaveRequest req) {
        Note n = new Note();
        n.setUserId(userId);
        n.setTitle(req.title().trim());
        n.setContent(req.content() == null ? "" : req.content());
        applySource(n, userId, req);
        return toDetail(saveWithGroup(n, userId, req.groupId()));
    }

    /** 整篇保存：标题、正文、所属分组一起覆盖；来源保持不变 */
    public NoteDetailVO update(Long userId, Long id, NoteSaveRequest req) {
        Note n = requireOwn(userId, id);
        n.setTitle(req.title().trim());
        n.setContent(req.content() == null ? "" : req.content());
        return toDetail(saveWithGroup(n, userId, req.groupId()));
    }

    public void delete(Long userId, Long id) {
        noteRepository.delete(requireOwn(userId, id));
    }

    @Transactional
    public int move(Long userId, NoteMoveRequest req) {
        Long groupId = req.groupId();
        if (groupId != null) {
            groupService.requireOwn(userId, groupId);
        }
        // 去重后再更新；不属于当前用户的 id 不会被这条语句碰到
        return noteRepository.moveAll(userId, new ArrayList<>(new LinkedHashSet<>(req.ids())), groupId);
    }

    // ===== 内部 =====

    private Note requireOwn(Long userId, Long id) {
        return noteRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
    }

    /** 保存并把最新状态返回：必须用 save 返回的那个对象，传入的 n 是游离态，更新时间等字段不会跟着变 */
    private Note saveWithGroup(Note n, Long userId, Long groupId) {
        if (groupId != null) {
            groupService.requireOwn(userId, groupId);
        }
        n.setGroupId(groupId);
        return noteRepository.save(n);
    }

    /** 新建时记录来源；非法的来源类型按手动处理，来源对话必须是自己的 */
    private void applySource(Note n, Long userId, NoteSaveRequest req) {
        String type = req.sourceType() == null ? Note.SOURCE_MANUAL : req.sourceType();
        List<Long> ids = req.sourceConversationIds() == null ? List.of() : req.sourceConversationIds();
        if (!SOURCE_TYPES.contains(type)) {
            type = Note.SOURCE_MANUAL;
        }
        if (!ids.isEmpty()) {
            if (type.equals(Note.SOURCE_MANUAL)) {
                type = Note.SOURCE_EXTRACT;
            }
            List<Long> distinct = new ArrayList<>(new LinkedHashSet<>(ids));
            for (Long cid : distinct) {
                AiConversation c = conversationRepository.findByIdAndUserId(cid, userId)
                        .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND.getCode(), "来源对话不存在或无权访问"));
            }
            n.setSourceType(type);
            n.setSourceJson(toJson(distinct));
        } else {
            n.setSourceType(type);
            n.setSourceJson(null);
        }
    }

    private String toJson(List<Long> ids) {
        try {
            return objectMapper.writeValueAsString(ids);
        } catch (Exception e) {
            return null;
        }
    }

    private List<Long> parseIds(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            List<Long> ids = objectMapper.readValue(json, ID_LIST);
            return ids == null ? List.of() : ids;
        } catch (Exception e) {
            return List.of();
        }
    }

    private NoteDetailVO toDetail(Note n) {
        return new NoteDetailVO(n.getId(), n.getGroupId(), n.getTitle(), n.getContent(), n.getSourceType(),
                parseIds(n.getSourceJson()), n.getCreatedAt(), n.getUpdatedAt());
    }
}
