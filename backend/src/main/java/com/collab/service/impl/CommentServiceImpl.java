package com.collab.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.collab.config.NotificationWebSocketHandler;
import com.collab.dto.CommentDTO;
import com.collab.entity.Comment;
import com.collab.entity.Document;
import com.collab.entity.DocumentPermission;
import com.collab.entity.Notification;
import com.collab.entity.User;
import com.collab.mapper.CommentMapper;
import com.collab.mapper.DocumentMapper;
import com.collab.mapper.DocumentPermissionMapper;
import com.collab.service.NotificationService;
import com.collab.service.CommentService;
import com.collab.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment> implements CommentService {

    @Autowired
    private UserService userService;

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationWebSocketHandler notificationHandler;

    @Autowired
    private DocumentMapper documentMapper;

    @Autowired
    private DocumentPermissionMapper documentPermissionMapper;

    @Override
    public CommentDTO addComment(Comment comment) {
        comment.setCreatedAt(LocalDateTime.now());
        comment.setResolved(false);
        save(comment);

        // Parse mentions
        processMentions(comment);

        // If it's a reply, notify the parent comment owner (unless self)
        if (comment.getParentId() != null) {
            Comment parent = getById(comment.getParentId());
            if (parent != null && !parent.getUserId().equals(comment.getUserId())) {
                createAndSendNotification(parent.getUserId(), comment.getUserId(), comment.getDocumentId(), "REPLY", "Replied to your comment");
            }
        }
        
        // Broadcast update to all collaborators
        broadcastCommentUpdate(comment.getDocumentId(), comment.getUserId());
        
        // Convert to DTO
        CommentDTO dto = new CommentDTO();
        BeanUtils.copyProperties(comment, dto);
        User user = userService.getById(comment.getUserId());
        if (user != null) {
            dto.setUsername(user.getUsername());
        } else {
            dto.setUsername("Unknown");
        }

        return dto;
    }
    
    private void broadcastCommentUpdate(Long documentId, Long senderId) {
        Set<Long> userIdsToNotify = new HashSet<>();
        
        // 1. Add Owner
        Document doc = documentMapper.selectById(documentId);
        if (doc != null) {
            userIdsToNotify.add(doc.getOwnerId());
        }
        
        // 2. Add Collaborators
        List<DocumentPermission> permissions = documentPermissionMapper.selectList(
            new QueryWrapper<DocumentPermission>().eq("document_id", documentId)
        );
        for (DocumentPermission perm : permissions) {
            userIdsToNotify.add(perm.getUserId());
        }
        
        // 3. Send WebSocket Message
        for (Long userId : userIdsToNotify) {
            // We can even send to sender to ensure consistency, though frontend might handle it.
            notificationHandler.sendNotification(userId, "REFRESH_COMMENTS");
        }
    }

    @Override
    public List<CommentDTO> getCommentsByDocument(Long documentId) {
        List<Comment> comments = list(new QueryWrapper<Comment>().eq("document_id", documentId).orderByAsc("created_at"));
        
        if (comments.isEmpty()) {
            return new ArrayList<>();
        }
        
        // Batch fetch users to avoid N+1 problem
        Set<Long> userIds = comments.stream().map(Comment::getUserId).collect(Collectors.toSet());
        Map<Long, String> userMap = userService.listByIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername));
                
        return comments.stream().map(c -> {
            CommentDTO dto = new CommentDTO();
            BeanUtils.copyProperties(c, dto);
            dto.setUsername(userMap.getOrDefault(c.getUserId(), "Unknown"));
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    public void resolveThread(String threadId) {
        // Find documentId first to broadcast
        Comment one = getOne(new QueryWrapper<Comment>().eq("thread_id", threadId).last("LIMIT 1"));
        
        update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Comment>()
                .eq("thread_id", threadId)
                .set("resolved", true));
                
        if (one != null) {
            broadcastCommentUpdate(one.getDocumentId(), one.getUserId());
        }
    }

    private void processMentions(Comment comment) {
        if (comment.getContent() == null) return;
        // Updated regex to support wider range of characters for usernames (including unicode/Chinese)
        // Matches @ followed by any non-whitespace characters
        Pattern pattern = Pattern.compile("@([^\\s@,，;；]+)"); 
        Matcher matcher = pattern.matcher(comment.getContent());
        while (matcher.find()) {
            String username = matcher.group(1);
            User user = userService.getOne(new QueryWrapper<User>().eq("username", username));
            if (user != null && !user.getId().equals(comment.getUserId())) {
                createAndSendNotification(user.getId(), comment.getUserId(), comment.getDocumentId(), "MENTION", "Mentioned you in a comment");
            }
        }
    }

    private void createAndSendNotification(Long recipientId, Long senderId, Long docId, String type, String message) {
        notificationService.createAndSendNotification(recipientId, senderId, docId, type, message);
    }
}
