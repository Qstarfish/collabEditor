package com.collab.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("document_permissions")
public class DocumentPermission {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long documentId;
    private Long userId;
    
    // "READ", "WRITE"
    private String permissionType;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(exist = false)
    private String username;
}
