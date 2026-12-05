package com.website.ai.dto;

/**
 * 分组视图对象，附带该组下的笔记数。
 */
public record NoteGroupVO(Long id, String name, int noteCount) {
}
