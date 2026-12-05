package com.website.ai.service;

import com.website.ai.dto.NoteGroupRequest;
import com.website.ai.dto.NoteGroupVO;
import com.website.ai.entity.NoteGroup;
import com.website.ai.repository.NoteGroupRepository;
import com.website.ai.repository.NoteRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 笔记分组服务。一期为单级分组；「未分组」不是记录，见 Note.groupId。
 */
@Service
public class NoteGroupService {

    private final NoteGroupRepository groupRepository;
    private final NoteRepository noteRepository;

    public NoteGroupService(NoteGroupRepository groupRepository, NoteRepository noteRepository) {
        this.groupRepository = groupRepository;
        this.noteRepository = noteRepository;
    }

    public List<NoteGroupVO> list(Long userId) {
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : noteRepository.countByGroupId(userId)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        List<NoteGroupVO> result = new ArrayList<>();
        for (NoteGroup g : groupRepository.findByUserIdOrderBySortOrderAscIdAsc(userId)) {
            result.add(new NoteGroupVO(g.getId(), g.getName(), counts.getOrDefault(g.getId(), 0)));
        }
        return result;
    }

    public NoteGroupVO create(Long userId, NoteGroupRequest req) {
        String name = req.name().trim();
        if (groupRepository.existsByUserIdAndName(userId, name)) {
            throw new BizException(40900, "已有同名的分组");
        }
        List<NoteGroup> existing = groupRepository.findByUserIdOrderBySortOrderAscIdAsc(userId);
        NoteGroup g = new NoteGroup();
        g.setUserId(userId);
        g.setName(name);
        // 新分组排在最后
        g.setSortOrder(existing.isEmpty() ? 0 : existing.get(existing.size() - 1).getSortOrder() + 1);
        groupRepository.save(g);
        return new NoteGroupVO(g.getId(), g.getName(), 0);
    }

    public NoteGroupVO rename(Long userId, Long id, NoteGroupRequest req) {
        NoteGroup g = requireOwn(userId, id);
        String name = req.name().trim();
        if (!name.equals(g.getName()) && groupRepository.existsByUserIdAndName(userId, name)) {
            throw new BizException(40900, "已有同名的分组");
        }
        g.setName(name);
        groupRepository.save(g);
        int count = 0;
        for (Object[] row : noteRepository.countByGroupId(userId)) {
            if (((Number) row[0]).longValue() == id) {
                count = ((Number) row[1]).intValue();
            }
        }
        return new NoteGroupVO(g.getId(), g.getName(), count);
    }

    /** 删除分组。其中的笔记不删，只是回到「未分组」；两步必须同成功同失败 */
    @Transactional
    public void delete(Long userId, Long id) {
        NoteGroup g = requireOwn(userId, id);
        noteRepository.clearGroup(id, userId);
        groupRepository.delete(g);
    }

    /** 分组必须存在且属于当前用户，否则按不存在处理 */
    NoteGroup requireOwn(Long userId, Long id) {
        return groupRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
    }
}
