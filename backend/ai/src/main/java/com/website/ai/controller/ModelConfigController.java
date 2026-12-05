package com.website.ai.controller;

import com.website.ai.dto.ModelConfigRequest;
import com.website.ai.dto.ModelConfigVO;
import com.website.ai.service.ModelConfigService;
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
 * 模型配置接口。API Key 全程加密存储，接口只返回脱敏值。
 */
@RestController
@RequestMapping("/api/v1/ai/model-configs")
public class ModelConfigController {

    private final ModelConfigService service;

    public ModelConfigController(ModelConfigService service) {
        this.service = service;
    }

    @GetMapping
    public Result<List<ModelConfigVO>> list(@RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return Result.ok(service.list(requireUser(userId)));
    }

    @PostMapping
    public Result<ModelConfigVO> create(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @Valid @RequestBody ModelConfigRequest request) {
        return Result.ok(service.create(requireUser(userId), request));
    }

    @PutMapping("/{id}")
    public Result<ModelConfigVO> update(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                        @PathVariable("id") Long id,
                                        @Valid @RequestBody ModelConfigRequest request) {
        return Result.ok(service.update(requireUser(userId), id, request));
    }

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
