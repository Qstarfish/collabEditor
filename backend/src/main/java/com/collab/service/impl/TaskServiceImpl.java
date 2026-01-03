package com.collab.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.collab.entity.Task;
import com.collab.entity.User;
import com.collab.mapper.TaskMapper;
import com.collab.service.NotificationService;
import com.collab.service.TaskService;
import com.collab.service.UserService;
import com.collab.utils.UserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import com.collab.config.NotificationWebSocketHandler;
import com.collab.entity.Document;
import com.collab.entity.DocumentPermission;
import com.collab.mapper.DocumentMapper;
import com.collab.mapper.DocumentPermissionMapper;
import java.util.HashSet;
import java.util.Set;

@Service
public class TaskServiceImpl extends ServiceImpl<TaskMapper, Task> implements TaskService {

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

    private void broadcastTaskUpdate(Long documentId) {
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
            notificationHandler.sendNotification(userId, "REFRESH_TASKS");
        }
    }

    @Override
    public List<Task> getTasksByDocument(Long documentId) {
        List<Task> tasks = list(new QueryWrapper<Task>().eq("document_id", documentId).orderByDesc("created_at"));
        
        // Fill user names
        List<Long> userIds = tasks.stream().map(Task::getCreatorId).collect(Collectors.toList());
        userIds.addAll(tasks.stream().map(Task::getAssigneeId).collect(Collectors.toList()));
        
        if (!userIds.isEmpty()) {
            List<User> users = userService.listByIds(userIds);
            tasks.forEach(t -> {
                users.stream().filter(u -> u.getId().equals(t.getCreatorId())).findFirst().ifPresent(u -> t.setCreatorName(u.getUsername()));
                if (t.getAssigneeId() != null) {
                    users.stream().filter(u -> u.getId().equals(t.getAssigneeId())).findFirst().ifPresent(u -> t.setAssigneeName(u.getUsername()));
                }
            });
        }
        
        return tasks;
    }

    @Override
    public Task createTask(Task task) {
        Long userId = UserContext.getUserId();
        task.setCreatorId(userId);
        task.setStatus("PENDING");
        save(task);

        // Notify Assignee
        if (task.getAssigneeId() != null && !task.getAssigneeId().equals(userId)) {
            User creator = userService.getById(userId);
            String creatorName = creator != null ? creator.getUsername() : "Someone";
            notificationService.createAndSendNotification(
                task.getAssigneeId(), 
                userId, 
                task.getDocumentId(), 
                "TASK_ASSIGN" +
                        "" +
                        "ED",
                creatorName + " assigned you a task: " + (task.getContent().length() > 20 ? task.getContent().substring(0, 20) + "..." : task.getContent())
            );
        }
        
        broadcastTaskUpdate(task.getDocumentId());
        return task;
    }

    @Override
    public Task updateTaskStatus(Long taskId, String status) {
        Task task = getById(taskId);
        if (task == null) return null;

        Long currentUserId = UserContext.getUserId();
        // Permission Check: Only Creator or Assignee can update status
        if (!currentUserId.equals(task.getCreatorId()) && !currentUserId.equals(task.getAssigneeId())) {
            throw new RuntimeException("Access Denied: You are not the creator or assignee of this task.");
        }
        
        String oldStatus = task.getStatus();
        task.setStatus(status);
        updateById(task);
        
        User currentUser = userService.getById(currentUserId);
        String currentUserName = currentUser != null ? currentUser.getUsername() : "Someone";

        // Logic for notifications based on status transition
        if ("REVIEWING".equals(status) && !"REVIEWING".equals(oldStatus)) {
            // Assignee submitted for review -> Notify Creator
            if (!task.getCreatorId().equals(currentUserId)) {
                notificationService.createAndSendNotification(
                    task.getCreatorId(),
                    currentUserId,
                    task.getDocumentId(),
                    "TASK_REVIEW",
                    currentUserName + " submitted a task for review"
                );
            }
        } else if ("COMPLETED".equals(status) && !"COMPLETED".equals(oldStatus)) {
            // Creator confirmed completion -> Notify Assignee (if different)
            if (!task.getAssigneeId().equals(currentUserId)) {
                 notificationService.createAndSendNotification(
                    task.getAssigneeId(),
                    currentUserId,
                    task.getDocumentId(),
                    "TASK_COMPLETED",
                    currentUserName + " accepted your task completion"
                );
            }
        } else if ("PENDING".equals(status) && "REVIEWING".equals(oldStatus)) {
             // Creator rejected review -> Notify Assignee
             if (!task.getAssigneeId().equals(currentUserId)) {
                 notificationService.createAndSendNotification(
                    task.getAssigneeId(),
                    currentUserId,
                    task.getDocumentId(),
                    "TASK_REJECTED",
                    currentUserName + " rejected your task submission"
                );
            }
        }
        
        broadcastTaskUpdate(task.getDocumentId());
        return task;
    }

    @Override
    public void deleteTask(Long taskId) {
        Task task = getById(taskId);
        if (task != null) {
            Long docId = task.getDocumentId();
            removeById(taskId);
            broadcastTaskUpdate(docId);
        }
    }
}
