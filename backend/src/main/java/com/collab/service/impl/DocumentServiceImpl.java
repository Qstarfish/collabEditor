package com.collab.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.collab.config.NotificationWebSocketHandler;
import com.collab.entity.Document;
import com.collab.entity.DocumentPermission;
import com.collab.entity.DocumentVersion;
import com.collab.entity.User;
import com.collab.mapper.DocumentMapper;
import com.collab.mapper.DocumentPermissionMapper;
import com.collab.mapper.DocumentVersionMapper;
import com.collab.mapper.UserMapper;
import com.collab.service.DocumentService;
import com.collab.service.FileStorageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import com.baomidou.mybatisplus.core.metadata.IPage;

@Service
public class DocumentServiceImpl extends ServiceImpl<DocumentMapper, Document> implements DocumentService {



    @Autowired
    private DocumentVersionMapper documentVersionMapper;

    @Autowired
    private DocumentPermissionMapper documentPermissionMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private NotificationWebSocketHandler notificationHandler;

    @Autowired
    private FileStorageService fileStorageService;

    @Override
    public Document createDocument(String title, Long userId) {
        Document doc = new Document();
        doc.setTitle(title);
        doc.setOwnerId(userId);
        doc.setContent(""); // Empty initially (ignored in DB)
        doc.setIsTemplate(false);
        save(doc);
        
        // Init local file
        fileStorageService.saveContent(doc.getId(), "");
        
        return doc;
    }

    @Override
    public Document createFromTemplate(Long templateId, Long userId) {
        Document template = getById(templateId); // This calls getById below
        if (template == null || !Boolean.TRUE.equals(template.getIsTemplate())) {
            throw new RuntimeException("Template not found");
        }
        
        Document doc = new Document();
        doc.setTitle(template.getTitle() + " (Copy)");
        // Content is fetched from file in getById, so template.getContent() has it
        doc.setContent(template.getContent()); 
        doc.setOwnerId(userId);
        doc.setIsTemplate(false);
        save(doc);
        
        // Save to new file
        fileStorageService.saveContent(doc.getId(), template.getContent());
        
        return doc;
    }

    @Override
    public Document getById(java.io.Serializable id) {
        Document doc = super.getById(id);
        if (doc != null) {
            // Load content from file
            String content = fileStorageService.loadContent(doc.getId());
            doc.setContent(content != null ? content : "");
        }
        return doc;
    }

    @Override
    public boolean updateById(Document entity) {
        // Update DB metadata
        // To avoid writing content back to DB (if we want to phase it out), we could set content to null here.
        // But since we removed exist=false, MP will update it.
        // If we want to keep DB in sync or just ignore it? 
        // Let's set it to null so MP ignores it in update statement (if strategy is NOT_NULL)
        // Default MP strategy is ignore null.
        String contentToSave = entity.getContent();
        
        // Temporary: Set content to null for DB update to avoid large payload in SQL, 
        // UNLESS we want to keep DB as backup? User asked to save to file.
        // Let's just save to file and keep DB as is (or update it if we want double write).
        // User request: "save in ./backend/storage/docs". 
        // If we write to DB too, it's fine, but redundant.
        // Let's rely on MP's default behavior. If entity has content, it updates DB.
        
        boolean success = super.updateById(entity);
        
        // If content is provided, update file
        if (success && contentToSave != null) {
            fileStorageService.saveContent(entity.getId(), contentToSave);
            // Restore content in entity object in case caller needs it
            entity.setContent(contentToSave);
        }
        return success;
    }

//    @Override
//    public Page<Document> page(Page<Document> page, QueryWrapper<Document> queryWrapper) {
//        // We override this to handle custom "Shared with Me" logic if needed,
//        // but Controller calls service.page(pageParam, qw).
//        // Since we modified Mapper to have a custom method, we should expose a method in Service for it.
//        // But Controller constructs QueryWrapper manually.
//        // Let's rely on Controller to call specific service method if it's "Shared Only".
//        // OR we intercept here.
//        // But the Service interface signature for page is generic.
//        // Let's add a specific method to Service Interface and Impl.
//        return super.page(page, queryWrapper);
//    }
    
    @Override
    public Page<Document> listShared(Page<Document> page, Long userId, String keyword) {
        return (Page<Document>) baseMapper.selectSharedDocuments((IPage<?>) page, userId, keyword);
    }
    @Override
    @Transactional
    public void saveVersion(Long documentId, Long userId) {
        Document doc = getById(documentId); // Loads content from file
        if (doc == null) throw new RuntimeException("Document not found");

        // Calculate next version number
        QueryWrapper<DocumentVersion> qw = new QueryWrapper<>();
        qw.eq("document_id", documentId).orderByDesc("version_number").last("LIMIT 1");
        DocumentVersion lastVersion = documentVersionMapper.selectOne(qw);
        int nextVersion = (lastVersion == null) ? 1 : lastVersion.getVersionNumber() + 1;

        DocumentVersion version = new DocumentVersion();
        version.setDocumentId(documentId);
        version.setContent(doc.getContent());
        version.setVersionNumber(nextVersion);
        version.setCreatedBy(userId);
        
        documentVersionMapper.insert(version);
    }

    @Override
    public List<DocumentVersion> getVersions(Long documentId) {
        QueryWrapper<DocumentVersion> qw = new QueryWrapper<>();
        qw.eq("document_id", documentId).orderByDesc("version_number");
        return documentVersionMapper.selectList(qw);
    }

    @Override
    @Transactional
    public void rollback(Long documentId, Long versionId) {
        DocumentVersion version = documentVersionMapper.selectById(versionId);
        if (version == null) throw new RuntimeException("Version not found");
        
        // Update file
        fileStorageService.saveContent(documentId, version.getContent());
        
        // Update DB timestamp (optional, but good practice)
        Document doc = new Document();
        doc.setId(documentId);
        // doc.setContent is not needed for DB update, but updateById checks it for file update
        // Since we already called saveContent, we can skip setting content here OR set it to trigger updateById logic
        // Let's rely on updateById to be consistent
        doc.setContent(version.getContent());
        updateById(doc);
    }

    @Override
    public void addCollaborator(Long documentId, Long ownerId, String targetUsername, String permissionType) {
        Document doc = getById(documentId);
        if (doc == null) throw new RuntimeException("Document not found");
        if (!doc.getOwnerId().equals(ownerId)) throw new RuntimeException("Only owner can add collaborators");
        
        QueryWrapper<User> qw = new QueryWrapper<>();
        qw.eq("username", targetUsername);
        User targetUser = userMapper.selectOne(qw);
        if (targetUser == null) throw new RuntimeException("User '" + targetUsername + "' not found");
        if (targetUser.getId().equals(ownerId)) throw new RuntimeException("Cannot add yourself");

        DocumentPermission dp = new DocumentPermission();
        dp.setDocumentId(documentId);
        dp.setUserId(targetUser.getId());
        dp.setPermissionType(permissionType);
        
        try {
            documentPermissionMapper.insert(dp);
            
            // Send notification
            String msg = String.format("{\"type\":\"invite\",\"documentId\":%d,\"title\":\"%s\",\"owner\":\"%s\"}", 
                    doc.getId(), doc.getTitle(), userMapper.selectById(ownerId).getUsername());
            notificationHandler.sendNotification(targetUser.getId(), msg);
            
        } catch (Exception e) {
            throw new RuntimeException("Collaborator already exists or DB error");
        }
    }

    @Override
    public void removeCollaborator(Long documentId, Long ownerId, Long targetUserId) {
        Document doc = getById(documentId);
        if (doc == null) throw new RuntimeException("Document not found");
        if (!doc.getOwnerId().equals(ownerId)) throw new RuntimeException("Only owner can remove collaborators");
        
        QueryWrapper<DocumentPermission> qw = new QueryWrapper<>();
        qw.eq("document_id", documentId).eq("user_id", targetUserId);
        documentPermissionMapper.delete(qw);
    }

    @Override
    public List<DocumentPermission> getCollaborators(Long documentId, Long userId) {
        Document doc = getById(documentId);
        if (doc == null) throw new RuntimeException("Document not found");
        
        // Only owner or collaborators can see the list
        if (!doc.getOwnerId().equals(userId) && !hasPermission(documentId, userId, "READ")) {
            throw new RuntimeException("Access Denied");
        }
        
        // Use XML mapper or custom query to join user table
        // For simplicity with MP, we can fetch list and populate username manually or use a DTO
        // Let's use MP's join capability if available or loop
        QueryWrapper<DocumentPermission> qw = new QueryWrapper<>();
        qw.eq("document_id", documentId);
        List<DocumentPermission> list = documentPermissionMapper.selectList(qw);
        
        // Populate username (transient field or DTO)
        // Since DocumentPermission is an entity, we can add a non-persistent field "username"
        for (DocumentPermission dp : list) {
            User u = userMapper.selectById(dp.getUserId());
            if (u != null) {
                dp.setUsername(u.getUsername());
            }
        }
        return list;
    }

    @Override
    public boolean hasPermission(Long documentId, Long userId, String permissionType) {
        Document doc = getById(documentId);
        if (doc == null) return false;
        if (doc.getOwnerId().equals(userId)) return true; // Owner has all permissions
        
        QueryWrapper<DocumentPermission> qw = new QueryWrapper<>();
        qw.eq("document_id", documentId).eq("user_id", userId);
        DocumentPermission dp = documentPermissionMapper.selectOne(qw);
        
        if (dp == null) return false;
        
        if ("READ".equals(permissionType)) {
            return true; // Any permission implies READ
        } else if ("WRITE".equals(permissionType)) {
            return "WRITE".equals(dp.getPermissionType());
        }
        
        return false;
    }
}
