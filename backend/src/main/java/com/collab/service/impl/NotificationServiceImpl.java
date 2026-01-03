package com.collab.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.collab.entity.Notification;
import com.collab.mapper.NotificationMapper;
import com.collab.service.NotificationService;
import org.springframework.stereotype.Service;

import com.collab.config.NotificationWebSocketHandler;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.List;
import java.time.LocalDateTime;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;

@Service
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements NotificationService {

    @Autowired
    private NotificationWebSocketHandler notificationHandler;

    @Override
    public void createAndSendNotification(Long recipientId, Long senderId, Long documentId, String type, String message) {
        Notification notification = new Notification();
        notification.setRecipientId(recipientId);
        notification.setSenderId(senderId);
        notification.setDocumentId(documentId);
        notification.setType(type);
        notification.setMessage(message);
        notification.setIsRead(false);
        notification.setIsDeleted(false);
        notification.setCreatedAt(LocalDateTime.now());
        save(notification);

        // Send realtime notification
        try {
            ObjectMapper om = new ObjectMapper();
            Map<String, Object> payload = new HashMap<>();
            payload.put("type", type);
            payload.put("message", message);
            payload.put("documentId", documentId);
            payload.put("senderId", senderId);
            payload.put("id", notification.getId());
            payload.put("createdAt", notification.getCreatedAt().toString());
            
            notificationHandler.sendNotification(recipientId, om.writeValueAsString(payload));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public List<Notification> getUserNotifications(Long userId, String type, Boolean isRead) {
        QueryWrapper<Notification> query = new QueryWrapper<>();
        query.eq("recipient_id", userId);
        query.eq("is_deleted", false); // Only show non-deleted
        
        if (type != null && !type.isEmpty() && !type.equals("ALL")) {
            if (type.equals("TASK")) {
                query.likeRight("type", "TASK");
            } else {
                query.eq("type", type);
            }
        }
        
        if (isRead != null) {
            query.eq("is_read", isRead);
        }
        
        query.orderByDesc("created_at");
        return list(query);
    }

    @Override
    public void markAsRead(Long id) {
        Notification n = new Notification();
        n.setId(id);
        n.setIsRead(true);
        updateById(n);
    }

    @Override
    public void markAllAsRead(Long userId) {
        update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Notification>()
            .eq("recipient_id", userId)
            .set("is_read", true));
    }

    @Override
    public void softDelete(Long id) {
        Notification n = new Notification();
        n.setId(id);
        n.setIsDeleted(true);
        updateById(n);
    }

    @Override
    public void clearAll(Long userId) {
        // Soft delete all for user
        update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Notification>()
            .eq("recipient_id", userId)
            .set("is_deleted", true));
    }
}
