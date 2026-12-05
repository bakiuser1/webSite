package com.website.ai.controller;

import com.website.ai.dto.AttachmentVO;
import com.website.ai.service.AttachmentService;
import com.website.ai.service.ObjectStorageService;
import com.website.ai.entity.AiAttachment;
import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 附件接口：上传（多文件）与下载。
 */
@RestController
@RequestMapping("/api/v1/ai/attachments")
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final ObjectStorageService storage;

    public AttachmentController(AttachmentService attachmentService, ObjectStorageService storage) {
        this.attachmentService = attachmentService;
        this.storage = storage;
    }

    @PostMapping
    public Result<List<AttachmentVO>> upload(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                             @RequestParam("conversationId") Long conversationId,
                                             @RequestParam("files") MultipartFile[] files) {
        return Result.ok(attachmentService.upload(requireUser(userId), conversationId, files));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<InputStreamResource> download(@RequestHeader(value = "X-User-Id", required = false) Long userId,
                                                        @PathVariable("id") Long id) {
        Long uid = requireUser(userId);
        AiAttachment a = attachmentService.getOwned(uid, id);
        String encoded = URLEncoder.encode(a.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(a.getFileSize())
                .body(new InputStreamResource(storage.download(a.getObjectName())));
    }

    private Long requireUser(Long userId) {
        if (userId == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return userId;
    }
}
