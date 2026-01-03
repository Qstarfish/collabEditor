package com.collab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("notifications")
public class Notification {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long recipientId;
    private Long senderId;
    private Long documentId;
    private String type; // MENTION, REPLY
    private String message;
    private Boolean isRead;
    private Boolean isDeleted; // Soft delete flag
    private LocalDateTime createdAt;
}
