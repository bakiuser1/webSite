package com.website.ai.controller;

import com.website.ai.dto.ExtractRequest;
import com.website.ai.dto.ExtractResultVO;
import com.website.ai.dto.NoteDetailVO;
import com.website.ai.dto.NoteMoveRequest;
import com.website.ai.dto.NoteSaveRequest;
import com.website.ai.dto.NoteVO;
import com.website.ai.service.NoteExtractService;
import com.website.ai.service.NoteService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 笔记接口：增删改查、批量移动、从对话提炼。
 */
@RestController
@RequestMapping("/api/v1/ai/notes")
public class NoteController {

    private final NoteService noteService;
    private final NoteExtractService extractService;

    public NoteController(NoteService noteService, NoteExtractService extractService) {
        this.noteService = noteService;
        this.extractService = extractService;
    }

    /**
     * 笔记列表。不传参数取全部；groupId 取某个分组；ungrouped=true 取未分组。
     */
    @GetMapping
    public Result<List<NoteVO>> list(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                     @RequestParam(value = "groupId", required = false) Long groupId,
                                     @RequestParam(value = "ungrouped", required = false, defaultValue = "false") boolean ungrouped) {
        return Result.ok(noteService.list(requireUser(userId), groupId, ungrouped));
    }

    @GetMapping("/{id}")
    public Result<NoteDetailVO> get(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                     @PathVariable("id") Long id) {
        return Result.ok(noteService.get(requireUser(userId), id));
    }

    @PostMapping
    public Result<NoteDetailVO> create(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                       @Valid @RequestBody NoteSaveRequest request) {
        return Result.ok(noteService.create(requireUser(userId), request));
    }

    @PutMapping("/{id}")
    public Result<NoteDetailVO> update(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @PathVariable("id") Long id,
                                        @Valid @RequestBody NoteSaveRequest request) {
        return Result.ok(noteService.update(requireUser(userId), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                               @PathVariable("id") Long id) {
        noteService.delete(requireUser(userId), id);
        return Result.ok();
    }

    /** 批量移动到目标分组；groupId 为空表示移到「未分组」 */
    @PostMapping("/move")
    public Result<Integer> move(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                @Valid @RequestBody NoteMoveRequest request) {
        return Result.ok(noteService.move(requireUser(userId), request));
    }

    /** 从对话提炼笔记：只返回草稿，不落库 */
    @PostMapping("/extract")
    public Result<ExtractResultVO> extract(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                           @Valid @RequestBody ExtractRequest request) {
        return Result.ok(extractService.extract(requireUser(userId), request));
    }

    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
