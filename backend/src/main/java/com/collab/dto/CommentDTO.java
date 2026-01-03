package com.collab.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class CommentDTO {
    private Long id;
    private Long documentId;
    private String threadId;
    private String content;
    private Long userId;
    private String username; // Added username field
    private Long parentId;
    private Boolean resolved;
    private LocalDateTime createdAt;
}
