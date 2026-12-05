package com.website.ai.controller;

import com.website.ai.dto.NoteGroupRequest;
import com.website.ai.dto.NoteGroupVO;
import com.website.ai.service.NoteGroupService;
import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 笔记分组接口：列表、新建、改名、删除。
 */
@RestController
@RequestMapping("/api/v1/ai/note-groups")
public class NoteGroupController {

    private final NoteGroupService service;

    public NoteGroupController(NoteGroupService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<NoteGroupVO>> list(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(service.list(requireUser(userId)));
    }

    @PostMapping
    public Result<NoteGroupVO> create(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                      @Valid @RequestBody NoteGroupRequest request) {
        return Result.ok(service.create(requireUser(userId), request));
    }

    @PutMapping("/{id}")
    public Result<NoteGroupVO> rename(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                      @PathVariable("id") Long id,
                                      @Valid @RequestBody NoteGroupRequest request) {
        return Result.ok(service.rename(requireUser(userId), id, request));
    }

    /** 删除分组，其中的笔记回到「未分组」 */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                               @PathVariable("id") Long id) {
        service.delete(requireUser(userId), id);
        return Result.ok();
    }

    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
