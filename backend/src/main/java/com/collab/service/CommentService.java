package com.collab.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.collab.dto.CommentDTO;
import com.collab.entity.Comment;
import java.util.List;

public interface CommentService extends IService<Comment> {
    CommentDTO addComment(Comment comment);
    List<CommentDTO> getCommentsByDocument(Long documentId);
    void resolveThread(String threadId);
}
