package com.website.ai.dto;

/**
 * 附件视图对象。
 */
public record AttachmentVO(Long id, String fileName, String fileUrl, Long fileSize, String contentType, String kind) {
}
