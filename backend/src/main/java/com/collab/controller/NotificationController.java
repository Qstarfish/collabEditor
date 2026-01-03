package com.collab.controller;

import com.collab.entity.Notification;
import com.collab.service.NotificationService;
import com.collab.utils.Result;
import com.collab.utils.UserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @GetMapping
    public Result<List<Notification>> getNotifications(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Boolean isRead
    ) {
        Long userId = UserContext.getUserId();
        return Result.success(notificationService.getUserNotifications(userId, type, isRead));
    }

    @PutMapping("/{id}/read")
    public Result<String> markAsRead(@PathVariable Long id) {
        notificationService.markAsRead(id);
        return Result.success("Marked as read");
    }

    @PutMapping("/read-all")
    public Result<String> markAllAsRead() {
        Long userId = UserContext.getUserId();
        notificationService.markAllAsRead(userId);
        return Result.success("All marked as read");
    }

    @DeleteMapping("/{id}")
    public Result<String> deleteNotification(@PathVariable Long id) {
        notificationService.softDelete(id);
        return Result.success("Notification deleted");
    }

    @DeleteMapping("/clear")
    public Result<String> clearAllNotifications() {
        Long userId = UserContext.getUserId();
        notificationService.clearAll(userId);
        return Result.success("All notifications cleared");
    }
}
