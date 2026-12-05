package com.website.ai.controller;

import com.website.ai.dto.ReindexResultVO;
import com.website.ai.service.ConversationIndexService;
import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话检索接口：索引重建。
 */
@RestController
@RequestMapping("/api/v1/ai/search")
public class SearchController {

    private final ConversationIndexService indexService;

    public SearchController(ConversationIndexService indexService) {
        this.indexService = indexService;
    }

    /** 只重建当前登录用户自己的会话索引 */
    @PostMapping("/reindex")
    public Result<ReindexResultVO> reindex(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return Result.ok(indexService.reindex(userId));
    }
}
