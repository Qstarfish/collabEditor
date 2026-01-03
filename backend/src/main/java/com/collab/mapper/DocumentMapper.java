package com.collab.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.collab.entity.Document;
import org.apache.ibatis.annotations.Mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface DocumentMapper extends BaseMapper<Document> {
    
    @Select("SELECT d.*, dp.permission_type as permissionType " +
            "FROM documents d " +
            "JOIN document_permissions dp ON d.id = dp.document_id " +
            "WHERE dp.user_id = #{userId} " +
            "AND d.is_template = 0 " +
            "AND d.deleted = 0 " +
            "AND (d.title LIKE CONCAT('%', #{keyword}, '%') OR #{keyword} IS NULL) " +
            "ORDER BY d.updated_at DESC")
    IPage<Document> selectSharedDocuments(IPage<?> page, @Param("userId") Long userId, @Param("keyword") String keyword);
}
