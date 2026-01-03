package com.collab.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("documents")
public class Document {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;
    
    // Use strategy to ignore on insert/update but allow select if needed manually
    // Actually, if we use exist=false, MP completely ignores it.
    // If we want to support migration from DB to File, we should remove exist=false
    // but ensure we don't write to it in normal flow.
    // However, the cleanest way is to keep exist=false and use a separate method or raw SQL for migration if needed.
    // Given the user issue "can't load old docs", and old docs have content in DB but no file.
    // We should enable DB mapping for reading, but maybe avoid writing?
    // Let's remove @TableField(exist = false) so MP can read it.
    // But we need to make sure we don't overwrite DB content with empty if we save?
    // Or actually, we WANT to stop using DB for content.
    // If we remove exist=false, MP will try to read/write it.
    // If we set content to null in entity before saving, MP update(entity) might ignore null if configured to ignore nulls (default).
    // Let's remove the annotation to allow reading old data.
    private String content; // Stored as JSON string or HTML
    private Long ownerId;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;

    private Boolean isTemplate;

    @TableField(exist = false)
    private String permissionType;
}
