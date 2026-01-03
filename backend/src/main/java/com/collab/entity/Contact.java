package com.collab.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("contacts")
public class Contact {
    @TableId(type = IdType.AUTO)
    private Long id;
    
    private Long userId;
    private Long contactUserId;
    private LocalDateTime createdAt;
    
    @TableField(exist = false)
    private String username; // Contact's username
    
    @TableField(exist = false)
    private String avatar; // Contact's avatar
    
    @TableField(exist = false)
    private Integer unreadCount; // Transient field for UI
}
