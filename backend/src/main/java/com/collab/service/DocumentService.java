package com.collab.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.collab.entity.Document;
import com.collab.entity.DocumentPermission;
import com.collab.entity.DocumentVersion;
import java.util.List;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

public interface DocumentService extends IService<Document> {
    Document createDocument(String title, Long userId);
    Document createFromTemplate(Long templateId, Long userId);

    Page<Document> listShared(Page<Document> page, Long userId, String keyword);
    void saveVersion(Long documentId, Long userId);
    List<DocumentVersion> getVersions(Long documentId);
    void rollback(Long documentId, Long versionId);
    
    // ACL
    void addCollaborator(Long documentId, Long ownerId, String targetUsername, String permissionType);
    void removeCollaborator(Long documentId, Long ownerId, Long targetUserId);
    List<DocumentPermission> getCollaborators(Long documentId, Long userId);
    boolean hasPermission(Long documentId, Long userId, String permissionType);


}
