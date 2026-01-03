package com.collab.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.collab.entity.Contact;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface ContactMapper extends BaseMapper<Contact> {
    
    @Select("SELECT c.*, u.username, u.avatar " +
            "FROM contacts c " +
            "JOIN users u ON c.contact_user_id = u.id " +
            "WHERE c.user_id = #{userId} " +
            "ORDER BY c.created_at DESC")
    List<Contact> selectContactsWithUserInfo(@Param("userId") Long userId);
}
