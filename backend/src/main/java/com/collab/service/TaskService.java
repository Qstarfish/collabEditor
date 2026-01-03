package com.collab.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.collab.entity.Task;
import java.util.List;

public interface TaskService extends IService<Task> {
    List<Task> getTasksByDocument(Long documentId);
    Task createTask(Task task);
    Task updateTaskStatus(Long taskId, String status);
    void deleteTask(Long taskId);
}
