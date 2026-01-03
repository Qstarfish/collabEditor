package com.collab.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("document_versions")
public class DocumentVersion {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long documentId;
    private String content;
    private Integer versionNumber;
    private Long createdBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
