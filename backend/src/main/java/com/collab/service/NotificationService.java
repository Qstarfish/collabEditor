package com.collab.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.collab.entity.Notification;
import java.util.List;

public interface NotificationService extends IService<Notification> {
    List<Notification> getUserNotifications(Long userId, String type, Boolean isRead);
    void markAsRead(Long id);
    void markAllAsRead(Long userId);
    void softDelete(Long id);
    void clearAll(Long userId);
    void createAndSendNotification(Long recipientId, Long senderId, Long documentId, String type, String message);
}
