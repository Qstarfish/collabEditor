package com.collab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("chat_messages")
public class ChatMessage {
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long senderId;
    private Long receiverId;
    
    // Optional: Keep for document context if needed, otherwise null for IM
    private Long documentId; 
    
    // Legacy field, mapped to senderId conceptually if needed, or just ignored
    @TableField(exist = false)
    private Long userId; 

    private String content;
    private String type; // TEXT, SIGNAL (WebRTC), SYSTEM
    private LocalDateTime createdAt;
}
