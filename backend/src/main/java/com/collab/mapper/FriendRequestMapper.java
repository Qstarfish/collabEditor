package com.collab.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.collab.entity.FriendRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

@Mapper
public interface FriendRequestMapper extends BaseMapper<FriendRequest> {
    
    @Select("SELECT fr.*, u.username as senderName, u.avatar as senderAvatar " +
            "FROM friend_requests fr " +
            "JOIN users u ON fr.sender_id = u.id " +
            "WHERE fr.receiver_id = #{userId} " +
            "AND fr.status = 'PENDING' " +
            "ORDER BY fr.created_at DESC")
    List<FriendRequest> selectPendingRequests(@Param("userId") Long userId);
}
