package com.collab.controller;

import com.collab.dto.CommentDTO;
import com.collab.entity.Comment;
import com.collab.service.CommentService;
import com.collab.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/documents/{docId}/comments")
public class CommentController {

    @Autowired
    private CommentService commentService;

    @GetMapping
    public Result<List<CommentDTO>> getComments(@PathVariable Long docId) {
        return Result.success(commentService.getCommentsByDocument(docId));
    }

    @PostMapping
    public Result<CommentDTO> addComment(@PathVariable Long docId, @RequestBody Comment comment) {
        comment.setDocumentId(docId);
        return Result.success(commentService.addComment(comment));
    }

    @PutMapping("/resolve/{threadId}")
    public Result<String> resolveThread(@PathVariable Long docId, @PathVariable String threadId) {
        commentService.resolveThread(threadId);
        return Result.success("Thread resolved");
    }
}
