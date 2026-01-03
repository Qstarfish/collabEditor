package com.collab.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.collab.dto.DocumentDTO;
import com.collab.entity.Document;
import com.collab.entity.DocumentVersion;
import com.collab.service.DocumentService;
import com.collab.utils.JwtUtils;
import com.collab.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.collab.entity.DocumentPermission;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import javax.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/documents")
@CrossOrigin
public class DocumentController {

    @Autowired
    private DocumentService documentService;

    @Autowired
    private JwtUtils jwtUtils;

    private Long getUserId(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        return jwtUtils.getUserIdFromToken(token);
    }

    @PostMapping("/import")
    public Result<Document> importDoc(@RequestParam("file") MultipartFile file, @RequestHeader("Authorization") String token) {
        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            String filename = file.getOriginalFilename();
            if (filename != null && filename.contains(".")) {
                filename = filename.substring(0, filename.lastIndexOf("."));
            }
            Long userId = getUserId(token);
            Document doc = documentService.createDocument(filename, userId);
            doc.setContent(content);
            documentService.updateById(doc);
            return Result.success(doc);
        } catch (IOException e) {
            return Result.error(500, "Import failed: " + e.getMessage());
        }
    }

    @GetMapping("/{id}/export")
    public void exportDoc(@PathVariable Long id, HttpServletResponse response) throws IOException {
        Document doc = documentService.getById(id);
        if (doc == null) {
            response.setStatus(404);
            return;
        }
        
        response.setContentType("text/markdown; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + java.net.URLEncoder.encode(doc.getTitle(), "UTF-8") + ".md\"");
        response.getWriter().write(doc.getContent() != null ? doc.getContent() : "");
    }

    @PostMapping
    public Result<Document> create(@RequestBody DocumentDTO dto, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        Document doc = documentService.createDocument(dto.getTitle(), userId);
        if (Boolean.TRUE.equals(dto.getIsTemplate())) {
            doc.setIsTemplate(true);
            doc.setContent(dto.getContent());
            documentService.updateById(doc);
        }
        // Ensure the document is fully initialized before returning
        // This helps prevent race conditions when frontend immediately navigates to editor
        return Result.success(documentService.getById(doc.getId()));
    }

    @GetMapping("/templates")
    public Result<List<Document>> listTemplates() {
        QueryWrapper<Document> qw = new QueryWrapper<>();
        qw.eq("is_template", true);
        qw.orderByDesc("updated_at");
        return Result.success(documentService.list(qw));
    }

    @PostMapping("/template/{id}/use")
    public Result<Document> useTemplate(@PathVariable Long id, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        return Result.success(documentService.createFromTemplate(id, userId));
    }

    @GetMapping
    public Result<Page<Document>> list(@RequestParam(defaultValue = "1") Integer page,
                                       @RequestParam(defaultValue = "10") Integer size,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) Long authorId,
                                       @RequestParam(required = false) String startDate,
                                       @RequestParam(required = false) String endDate,
                                       @RequestParam(defaultValue = "updated_at") String sortField,
                                       @RequestParam(defaultValue = "desc") String sortOrder,
                                       @RequestParam(defaultValue = "false") Boolean sharedOnly,
                                       @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        Page<Document> pageParam = new Page<>(page, size);
        QueryWrapper<Document> qw = new QueryWrapper<>();
        
        // Base filter
        if (Boolean.TRUE.equals(sharedOnly)) {
            // Use custom query to fetch permissions
            return Result.success(documentService.listShared(pageParam, userId, keyword));
        } else {
            // My Documents: Only documents where I am the owner
            qw.eq("owner_id", userId);
            
            qw.eq("is_template", false);
            
            // Keyword filter
            if (keyword != null && !keyword.isEmpty()) {
                qw.like("title", keyword);
            }
            
            // Advanced filters
            if (authorId != null) {
                qw.eq("owner_id", authorId);
            }
            if (startDate != null && !startDate.isEmpty()) {
                qw.ge("created_at", startDate);
            }
            if (endDate != null && !endDate.isEmpty()) {
                qw.le("created_at", endDate);
            }
            
            // Sorting
            if (!List.of("updated_at", "created_at", "title").contains(sortField)) {
                sortField = "updated_at";
            }
            
            if ("asc".equalsIgnoreCase(sortOrder)) {
                qw.orderByAsc(sortField);
            } else {
                qw.orderByDesc(sortField);
            }
            
            return Result.success(documentService.page(pageParam, qw));
        }
    }

    @GetMapping("/{id}")
    public Result<Document> get(@PathVariable Long id) {
        return Result.success(documentService.getById(id));
    }

    @PutMapping("/{id}")
    public Result<Boolean> update(@PathVariable Long id, @RequestBody DocumentDTO dto) {
        System.out.println("Updating document: " + id);
        System.out.println("Title: " + dto.getTitle());
        System.out.println("Content Length: " + (dto.getContent() != null ? dto.getContent().length() : 0));
        
        Document doc = new Document();
        doc.setId(id);
        if (dto.getTitle() != null) doc.setTitle(dto.getTitle());
        if (dto.getContent() != null) doc.setContent(dto.getContent());
        return Result.success(documentService.updateById(doc));
    }

    @PostMapping("/{id}/versions")
    public Result<String> saveVersion(@PathVariable Long id, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        documentService.saveVersion(id, userId);
        return Result.success("Version saved");
    }

    @GetMapping("/{id}/versions")
    public Result<List<DocumentVersion>> getVersions(@PathVariable Long id) {
        return Result.success(documentService.getVersions(id));
    }

    @PostMapping("/{id}/rollback")
    public Result<String> rollback(@PathVariable Long id, @RequestParam Long versionId) {
        documentService.rollback(id, versionId);
        return Result.success("Rolled back successfully");
    }

    @PostMapping("/{id}/collaborators")
    public Result<String> addCollaborator(@PathVariable Long id, @RequestBody Map<String, String> body, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        String username = body.get("username");
        String permission = body.get("permission"); // READ or WRITE
        documentService.addCollaborator(id, userId, username, permission);
        return Result.success("Collaborator added");
    }

    @DeleteMapping("/{id}/collaborators/{targetUserId}")
    public Result<String> removeCollaborator(@PathVariable Long id, @PathVariable Long targetUserId, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        documentService.removeCollaborator(id, userId, targetUserId);
        return Result.success("Collaborator removed");
    }

    @GetMapping("/{id}/collaborators")
    public Result<List<DocumentPermission>> getCollaborators(@PathVariable Long id, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        return Result.success(documentService.getCollaborators(id, userId));
    }
}
