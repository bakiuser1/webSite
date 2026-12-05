package com.website.ai.service;

import com.website.ai.dto.AttachmentVO;
import com.website.ai.entity.AiAttachment;
import com.website.ai.repository.AiAttachmentRepository;
import com.website.ai.repository.AiConversationRepository;
import com.website.common.exception.BizException;
import com.website.common.result.ResultCode;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 附件服务：上传（带数量/大小/会话累计限制）与下载元数据。
 */
@Service
public class AttachmentService {

    private static final long MAX_FILE_SIZE = 30L * 1024 * 1024;      // 单文件 30MB
    private static final int MAX_FILES_PER_REQUEST = 10;              // 单次 10 个
    private static final int MAX_FILES_PER_CONVERSATION = 100;        // 会话累计 100 个

    private final AiAttachmentRepository repository;
    private final AiConversationRepository conversationRepository;
    private final ObjectStorageService storage;

    public AttachmentService(AiAttachmentRepository repository,
                             AiConversationRepository conversationRepository,
                             ObjectStorageService storage) {
        this.repository = repository;
        this.conversationRepository = conversationRepository;
        this.storage = storage;
    }

    public List<AttachmentVO> upload(Long userId, Long conversationId, MultipartFile[] files) {
        conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));

        if (files == null || files.length == 0) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "请选择要上传的文件");
        }
        if (files.length > MAX_FILES_PER_REQUEST) {
            throw new BizException(ResultCode.LIMIT_EXCEEDED.getCode(), "单次最多上传 10 个文件");
        }
        long existing = repository.countByConversationId(conversationId);
        if (existing + files.length > MAX_FILES_PER_CONVERSATION) {
            throw new BizException(ResultCode.LIMIT_EXCEEDED.getCode(), "该会话累计文件不能超过 100 个");
        }

        List<AttachmentVO> result = new ArrayList<>();
        for (MultipartFile f : files) {
            if (f.isEmpty()) {
                continue;
            }
            if (f.getSize() > MAX_FILE_SIZE) {
                throw new BizException(ResultCode.LIMIT_EXCEEDED.getCode(),
                        "单个文件不能超过 30MB：" + f.getOriginalFilename());
            }
            String objectName = "upload/" + UUID.randomUUID() + "-" + sanitize(f.getOriginalFilename());
            String url;
            try {
                url = storage.upload(objectName, f.getInputStream(), f.getSize(), f.getContentType());
            } catch (IOException e) {
                throw new BizException(ResultCode.SYSTEM_ERROR.getCode(), "读取上传文件失败");
            }

            AiAttachment a = new AiAttachment();
            a.setUserId(userId);
            a.setConversationId(conversationId);
            a.setFileName(f.getOriginalFilename());
            a.setObjectName(objectName);
            a.setFileUrl(url);
            a.setFileSize(f.getSize());
            a.setContentType(f.getContentType());
            a.setKind(AiAttachment.KIND_UPLOAD);
            repository.save(a);
            result.add(toVO(a));
        }
        return result;
    }

    /** 下载前取回附件（含 objectName），校验归属 */
    public AiAttachment getOwned(Long userId, Long id) {
        return repository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(ResultCode.RESOURCE_NOT_FOUND));
    }

    private String sanitize(String name) {
        return name == null ? "file" : name.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    private AttachmentVO toVO(AiAttachment a) {
        return new AttachmentVO(a.getId(), a.getFileName(), a.getFileUrl(), a.getFileSize(), a.getContentType(), a.getKind());
    }
}
