package com.collab.config;

import com.collab.entity.ChatMessage;
import com.collab.mapper.ChatMessageMapper;
import com.collab.utils.JwtUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    // Map<DocId, Set<Session>>
    private static final Map<Long, Set<WebSocketSession>> docSessions = new ConcurrentHashMap<>();
    // Map<SessionId, UserId>
    private static final Map<String, Long> sessionUsers = new ConcurrentHashMap<>();

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private ChatMessageMapper chatMessageMapper;
    
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String query = session.getUri().getQuery();
        Long userId = getUserIdFromQuery(query);
        Long docId = getDocIdFromQuery(query);

        if (userId == null || docId == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        sessionUsers.put(session.getId(), userId);
        docSessions.computeIfAbsent(docId, k -> ConcurrentHashMap.newKeySet()).add(session);
        
        // Send recent history (last 50)
        List<ChatMessage> history = chatMessageMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<ChatMessage>()
                .eq("document_id", docId)
                .orderByDesc("created_at")
                .last("LIMIT 50")
        );
        
        // Reverse to chronological order
        java.util.Collections.reverse(history);
        
        // Wrap in a structure
        Map<String, Object> payload = Map.of(
            "type", "HISTORY",
            "data", history
        );
        session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        Long userId = sessionUsers.get(session.getId());
        String query = session.getUri().getQuery();
        Long docId = getDocIdFromQuery(query);
        
        if (userId == null || docId == null) return;

        Map<String, Object> msgMap = objectMapper.readValue(message.getPayload(), Map.class);
        String type = (String) msgMap.get("type");
        String content = (String) msgMap.get("content");
        
        if ("MESSAGE".equals(type) || "VIDEO_CALL".equals(type)) {
            // Save to DB
            ChatMessage chatMessage = new ChatMessage();
            chatMessage.setDocumentId(docId);
            chatMessage.setUserId(userId);
            chatMessage.setContent(content);
            chatMessage.setType(type);
            chatMessage.setCreatedAt(LocalDateTime.now());
            chatMessageMapper.insert(chatMessage);
            
            // Broadcast
            Map<String, Object> payload = Map.of(
                "type", "NEW_MESSAGE",
                "data", chatMessage
            );
            // Ensure Jackson handles LocalDateTime correctly (as configured in yaml or custom module)
            // But if we are sending raw JSON, frontend might expect ISO string.
            // ObjectMapper by default might send timestamp array if not configured.
            // Our application.yml configured it, but this ObjectMapper instance is new.
            // Let's use the autowired ObjectMapper if possible, or configure this one.
            // Since we can't easily autowire ObjectMapper here (as it's a component), 
            // let's manually register JavaTimeModule or rely on string conversion.
            // Actually, we can autowire ObjectMapper.
            
            String json = objectMapper.writeValueAsString(payload);
            broadcast(docId, json);
        } else if ("SIGNAL".equals(type)) {
            // WebRTC Signaling: Forward to others
            // Expected payload: { type: "SIGNAL", targetUserId: 123, signalData: {...} }
            // But actually we are broadcasting to all others for mesh?
            // Or if it's targeted?
            // Let's assume mesh broadcasting for simplicity for now, but usually we need target.
            // If msgMap has 'targetUserId', send only to that user.
            
            Object targetIdObj = msgMap.get("targetUserId");
            if (targetIdObj != null) {
                Long targetId = Long.valueOf(targetIdObj.toString());
                sendToUser(docId, targetId, objectMapper.writeValueAsString(msgMap));
            } else {
                // Broadcast to all except sender
                broadcastExcept(docId, session, objectMapper.writeValueAsString(msgMap));
            }
        }
    }
    
    private void sendToUser(Long docId, Long userId, String message) {
        Set<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions != null) {
            for (WebSocketSession s : sessions) {
                Long uid = sessionUsers.get(s.getId());
                if (uid != null && uid.equals(userId) && s.isOpen()) {
                    try {
                        s.sendMessage(new TextMessage(message));
                    } catch (IOException e) {
                        // ignore
                    }
                }
            }
        }
    }

    private void broadcastExcept(Long docId, WebSocketSession senderSession, String message) {
        Set<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions != null) {
            sessions.forEach(s -> {
                if (s.isOpen() && !s.getId().equals(senderSession.getId())) {
                    try {
                        s.sendMessage(new TextMessage(message));
                    } catch (IOException e) {
                        // ignore
                    }
                }
            });
        }
    }

    private void broadcast(Long docId, String message) {
        Set<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions != null) {
            sessions.forEach(s -> {
                if (s.isOpen()) {
                    try {
                        s.sendMessage(new TextMessage(message));
                    } catch (IOException e) {
                        // ignore
                    }
                }
            });
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String query = session.getUri().getQuery();
        Long docId = getDocIdFromQuery(query);
        if (docId != null) {
            Set<WebSocketSession> sessions = docSessions.get(docId);
            if (sessions != null) {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    docSessions.remove(docId);
                }
            }
        }
        sessionUsers.remove(session.getId());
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

    private Long getDocIdFromQuery(String query) {
        if (query == null) return null;
        for (String param : query.split("&")) {
            String[] pair = param.split("=");
            if (pair.length == 2 && "docId".equals(pair[0])) {
                try {
                    return Long.parseLong(pair[1]);
                } catch (Exception e) {
                    return null;
                }
            }
        }
        return null;
    }
}
