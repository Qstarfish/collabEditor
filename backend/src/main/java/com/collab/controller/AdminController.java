package com.collab.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.collab.config.LogOperation;
import com.collab.config.PreAuthorize;
import com.collab.entity.OperationLog;
import com.collab.entity.Role;
import com.collab.mapper.OperationLogMapper;
import com.collab.service.RoleService;
import com.collab.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.collab.entity.Document;
import com.collab.service.DocumentService;

@RestController
@RequestMapping("/api/admin")
@CrossOrigin
public class AdminController {

    @Autowired
    private RoleService roleService;

    @Autowired
    private OperationLogMapper operationLogMapper;

    @Autowired
    private DocumentService documentService;

    @GetMapping("/documents")
    @PreAuthorize(hasRole = "ROLE_ADMIN")
    public Result<Page<Document>> listAllDocuments(@RequestParam(defaultValue = "1") Integer page,
                                                   @RequestParam(defaultValue = "10") Integer size,
                                                   @RequestParam(required = false) String keyword) {
        Page<Document> pageParam = new Page<>(page, size);
        QueryWrapper<Document> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.isEmpty()) {
            qw.and(wrapper -> wrapper.like("title", keyword).or().like("content", keyword));
        }
        qw.orderByDesc("updated_at");
        return Result.success(documentService.page(pageParam, qw));
    }

    @GetMapping("/roles")
    @PreAuthorize(hasRole = "ROLE_ADMIN")
    public Result<List<Role>> listRoles() {
        return Result.success(roleService.list());
    }

    @PostMapping("/users/{userId}/roles/{roleId}")
    @PreAuthorize(hasRole = "ROLE_ADMIN")
    @LogOperation("Assign Role")
    public Result<String> assignRole(@PathVariable Long userId, @PathVariable Long roleId) {
        roleService.assignRole(userId, roleId);
        return Result.success("Role assigned");
    }

    @GetMapping("/logs")
    @PreAuthorize(hasRole = "ROLE_ADMIN")
    public Result<List<OperationLog>> listLogs(@RequestParam(required = false) Long userId) {
        QueryWrapper<OperationLog> qw = new QueryWrapper<>();
        if (userId != null) {
            qw.eq("user_id", userId);
        }
        qw.orderByDesc("created_at");
        return Result.success(operationLogMapper.selectList(qw));
    }
}
