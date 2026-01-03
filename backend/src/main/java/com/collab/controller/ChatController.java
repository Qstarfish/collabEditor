package com.collab.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.collab.entity.ChatMessage;
import com.collab.mapper.ChatMessageMapper;
import com.collab.utils.JwtUtils;
import com.collab.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/chat")
@CrossOrigin
public class ChatController {

    @Autowired
    private ChatMessageMapper chatMessageMapper;

    @Autowired
    private JwtUtils jwtUtils;

    private Long getUserId(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        return jwtUtils.getUserIdFromToken(token);
    }

    @GetMapping("/history/{targetId}")
    public Result<List<ChatMessage>> getHistory(@PathVariable Long targetId, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        
        // Fetch messages where (sender=me AND receiver=target) OR (sender=target AND receiver=me)
        QueryWrapper<ChatMessage> qw = new QueryWrapper<>();
        qw.and(wrapper -> 
            wrapper.eq("sender_id", userId).eq("receiver_id", targetId)
        ).or(wrapper -> 
            wrapper.eq("sender_id", targetId).eq("receiver_id", userId)
        );
        
        qw.orderByAsc("created_at");
        // Limit? Maybe last 100
        // qw.last("LIMIT 100"); 
        
        return Result.success(chatMessageMapper.selectList(qw));
    }
}
