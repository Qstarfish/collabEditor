package com.collab.config;

import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.BinaryWebSocketHandler;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class CollabWebSocketHandler extends BinaryWebSocketHandler {

    // DocId -> Set<Session>
    private static final ConcurrentHashMap<String, Set<WebSocketSession>> documentSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String docId = getDocId(session);
        Long userId = (Long) session.getAttributes().get("userId");
        System.out.println("[WS Handler] Connection established. User: " + userId + ", Doc: " + docId + ", Session: " + session.getId());
        documentSessions.computeIfAbsent(docId, k -> Collections.newSetFromMap(new ConcurrentHashMap<>())).add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String docId = getDocId(session);
        Long userId = (Long) session.getAttributes().get("userId");
        System.out.println("[WS Handler] Connection closed. User: " + userId + ", Doc: " + docId + ", Status: " + status);
        Set<WebSocketSession> sessions = documentSessions.get(docId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                documentSessions.remove(docId);
            }
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        System.err.println("[WS Handler] Transport error for session " + session.getId() + ": " + exception.getMessage());
        exception.printStackTrace();
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // Fallback for text messages, though Yjs mostly uses binary
        broadcast(session, message);
    }

    @Override
    protected void handleBinaryMessage(WebSocketSession session, BinaryMessage message) throws Exception {
        // Check write permission for Updates (simplistic check, ideally parse Yjs)
        // But for now, we just broadcast. The HandshakeInterceptor ensures they have at least READ.
        // If we want to enforce Read-Only strictly on binary level, we need to parse Yjs messages.
        // System.out.println("Received binary message size: " + message.getPayloadLength());
        broadcast(session, message);
    }

    private void broadcast(WebSocketSession sender, Object message) {
        String docId = getDocId(sender);
        Set<WebSocketSession> sessions = documentSessions.get(docId);
        if (sessions != null) {
            // Pre-process message to safe byte array to avoid buffer reuse issues
            byte[] payloadBytes = null;
            String textPayload = null;

            if (message instanceof BinaryMessage) {
                ByteBuffer buffer = ((BinaryMessage) message).getPayload();
                payloadBytes = new byte[buffer.remaining()];
                buffer.get(payloadBytes);
            } else if (message instanceof TextMessage) {
                textPayload = ((TextMessage) message).getPayload();
            }

            for (WebSocketSession s : sessions) {
                if (s.isOpen() && !s.getId().equals(sender.getId())) {
                    try {
                        if (payloadBytes != null) {
                            s.sendMessage(new BinaryMessage(payloadBytes));
                        } else if (textPayload != null) {
                            s.sendMessage(new TextMessage(textPayload));
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }
        }
    }

    private String getDocId(WebSocketSession session) {
        String path = session.getUri().getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
