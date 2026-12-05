package com.website.file.controller;

import com.website.common.exception.BizException;
import com.website.common.result.Result;
import com.website.common.result.ResultCode;
import com.website.file.dto.UploadResult;
import com.website.file.service.ObjectStorageService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

/**
 * 图床接口。上传需要登录（网关校验凭证后透传 X-User-Id），此处只做文件级校验。
 */
@RestController
@RequestMapping("/api/v1/file")
public class FileController {

    private static final Set<String> ALLOWED_TYPES =
            Set.of("image/jpeg", "image/png", "image/gif", "image/webp");
    private static final long MAX_SIZE = 2 * 1024 * 1024; // 2MB

    private final ObjectStorageService storage;

    public FileController(ObjectStorageService storage) {
        this.storage = storage;
    }

    @PostMapping("/upload")
    public Result<UploadResult> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "请选择要上传的图片");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType)) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "仅支持 JPG/PNG/GIF/WebP 图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "图片大小不能超过 2MB");
        }

        String objectName = "img/" + UUID.randomUUID() + extension(contentType);
        try {
            String url = storage.upload(objectName, file.getInputStream(), file.getSize(), contentType);
            return Result.ok(new UploadResult(url, file.getOriginalFilename()));
        } catch (IOException e) {
            throw new BizException(ResultCode.SYSTEM_ERROR.getCode(), "读取上传文件失败");
        }
    }

    private String extension(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/gif" -> ".gif";
            case "image/webp" -> ".webp";
            default -> "";
        };
    }
}
