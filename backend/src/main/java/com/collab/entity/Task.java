package com.collab.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("tasks")
public class Task {
    @TableId(type = IdType.AUTO)
    private Long id;

    private Long documentId;
    private String content;
    private Long creatorId;
    private Long assigneeId;
    
    // PENDING, REVIEWING, COMPLETED
    private String status;
    
    private LocalDateTime dueDate;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;

    // View fields
    @TableField(exist = false)
    private String creatorName;

    @TableField(exist = false)
    private String assigneeName;
}
