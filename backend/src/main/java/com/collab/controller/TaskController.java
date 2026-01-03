package com.collab.controller;

import com.collab.entity.Task;
import com.collab.service.TaskService;
import com.collab.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TaskController {

    @Autowired
    private TaskService taskService;

    @GetMapping("/documents/{docId}/tasks")
    public Result<List<Task>> getTasks(@PathVariable Long docId) {
        return Result.success(taskService.getTasksByDocument(docId));
    }

    @PostMapping("/documents/{docId}/tasks")
    public Result<Task> createTask(@PathVariable Long docId, @RequestBody Task task) {
        task.setDocumentId(docId);
        return Result.success(taskService.createTask(task));
    }

    @PutMapping("/tasks/{taskId}/status")
    public Result<Task> updateTaskStatus(@PathVariable Long taskId, @RequestBody Task task) {
        return Result.success(taskService.updateTaskStatus(taskId, task.getStatus()));
    }

    @DeleteMapping("/tasks/{taskId}")
    public Result<String> deleteTask(@PathVariable Long taskId) {
        taskService.deleteTask(taskId);
        return Result.success("Deleted");
    }
}
