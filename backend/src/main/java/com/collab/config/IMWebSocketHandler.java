package com.collab.config;

import com.collab.entity.ChatMessage;
import com.collab.mapper.ChatMessageMapper;
import com.collab.utils.JwtUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.databind.SerializationFeature;

import com.collab.entity.Contact;
import com.collab.mapper.ContactMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

@Component
public class IMWebSocketHandler extends TextWebSocketHandler {

    // Map<UserId, Session>
    private static final Map<Long, WebSocketSession> userSessions = new ConcurrentHashMap<>();

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private ChatMessageMapper chatMessageMapper;
    
    @Autowired
    private ContactMapper contactMapper;
    
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String query = session.getUri().getQuery();
        Long userId = getUserIdFromQuery(query);

        if (userId == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        userSessions.put(userId, session);
        System.out.println("[IM] User connected: " + userId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            Long senderId = getUserIdFromSession(session);
            if (senderId == null) return;

            Map<String, Object> msgMap = objectMapper.readValue(message.getPayload(), Map.class);
            String type = (String) msgMap.get("type");
            
            if ("MESSAGE".equals(type)) {
                String content = (String) msgMap.get("content");
                Long receiverId = Long.valueOf(msgMap.get("receiverId").toString());
                
                // Check if they are friends
                QueryWrapper<Contact> qw = new QueryWrapper<>();
                qw.eq("user_id", receiverId).eq("contact_user_id", senderId);
                if (contactMapper.selectCount(qw) == 0) {
                    // Not friends (e.g. deleted)
                    sendErrorMessage(senderId, "You are no longer friends with this user.");
                    return;
                }
                
                // Save to DB
                ChatMessage chatMessage = new ChatMessage();
                chatMessage.setSenderId(senderId);
                chatMessage.setReceiverId(receiverId);
                chatMessage.setContent(content);
                chatMessage.setType("MESSAGE");
                chatMessage.setCreatedAt(LocalDateTime.now());
                chatMessageMapper.insert(chatMessage);
                
                // Send to receiver
                sendToUser(receiverId, chatMessage);
                // Send back to sender
                sendToUser(senderId, chatMessage);
                
            } else if ("SIGNAL".equals(type)) {
                // WebRTC Signal
                Long targetUserId = Long.valueOf(msgMap.get("targetUserId").toString());
                // Forward signal
                msgMap.put("senderId", senderId); // Ensure senderId is correct
                String json = objectMapper.writeValueAsString(msgMap);
                
                WebSocketSession targetSession = userSessions.get(targetUserId);
                if (targetSession != null && targetSession.isOpen()) {
                    targetSession.sendMessage(new TextMessage(json));
                }
            }
        } catch (Exception e) {
            System.err.println("[IM] Handle Error: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void sendErrorMessage(Long userId, String message) {
        try {
            WebSocketSession s = userSessions.get(userId);
            if (s != null && s.isOpen()) {
                Map<String, Object> payload = Map.of(
                    "type", "ERROR",
                    "message", message
                );
                s.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void sendToUser(Long userId, ChatMessage msg) {
        try {
            WebSocketSession s = userSessions.get(userId);
            if (s != null && s.isOpen()) {
                Map<String, Object> payload = Map.of(
                    "type", "NEW_MESSAGE",
                    "data", msg
                );
                s.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            }
        } catch (IOException e) {
            System.err.println("[IM] Send Error to " + userId + ": " + e.getMessage());
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        Long userId = getUserIdFromSession(session);
        if (userId != null) {
            userSessions.remove(userId);
            System.out.println("[IM] User disconnected: " + userId);
        }
    }

    private Long getUserIdFromQuery(String query) {
        if (query == null) return null;
        for (String param : query.split("&")) {
            String[] pair = param.split("=");
            if (pair.length == 2 && "token".equals(pair[0])) {
                try {
                    return jwtUtils.getUserIdFromToken(pair[1]);
                } catch (Exception e) {
                    return null;
                }
            }
        }
        return null;
    }
    
    private Long getUserIdFromSession(WebSocketSession session) {
        // We could store userId in session attributes during handshake, but we used a Map
        // Inefficient search, but map is usually small or we use attributes.
        // Let's use attributes if we set them. We didn't set attributes in Interceptor?
        // Our Interceptor validates but doesn't set attributes?
        // Actually we parsed token in afterConnectionEstablished.
        // Let's reverse lookup or better: store in session attributes.
        // Since we can't easily change Interceptor right now without reloading file, let's reverse lookup.
        for (Map.Entry<Long, WebSocketSession> entry : userSessions.entrySet()) {
            if (entry.getValue().getId().equals(session.getId())) {
                return entry.getKey();
            }
        }
        return null;
    }
}
