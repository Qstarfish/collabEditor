package com.collab.config;

import com.collab.service.DocumentService;
import com.collab.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy; // Import this
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.URI;
import java.util.Map;

@Component
public class WebSocketAuthInterceptor implements HandshakeInterceptor {

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    @Lazy // Add this annotation
    private DocumentService documentService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) throws Exception {
        // Extract query params
        URI uri = request.getURI();
        String query = uri.getQuery();
        String token = null;

        if (query != null) {
            String[] pairs = query.split("&");
            for (String pair : pairs) {
                String[] idx = pair.split("=");
                if (idx.length > 1 && "token".equals(idx[0])) {
                    token = idx[1];
                    break;
                }
            }
        }

        System.out.println("[WS Auth] Handshake request for: " + uri + ", Token present: " + (token != null));

        if (token == null) {
            System.out.println("[WS Auth] Token missing");
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }

        try {
            Long userId = jwtUtils.getUserIdFromToken(token);
            System.out.println("[WS Auth] Valid token for userId: " + userId);
            attributes.put("userId", userId);

            // Check document permission
            // Path: /ws/collab/{docId}
            String path = uri.getPath();
            String docIdStr = path.substring(path.lastIndexOf('/') + 1);
            
            // If path is /ws/notifications or /ws/im or /ws/chat, skip doc check or handle differently
            if (path.contains("/ws/notifications") || path.contains("/ws/im") || path.contains("/ws/chat")) {
                 return true;
            }

            try {
                Long docId = Long.parseLong(docIdStr);
                // Check if user is owner or has permission
                // We use "READ" as minimum requirement to connect
                if (!documentService.hasPermission(docId, userId, "READ")) {
                    System.out.println("[WS Auth] Permission denied for doc: " + docId);
                    response.setStatusCode(HttpStatus.FORBIDDEN);
                    return false;
                }
                
                // Store permission level for later use (e.g. blocking writes)
                boolean canWrite = documentService.hasPermission(docId, userId, "WRITE");
                attributes.put("canWrite", canWrite);
                System.out.println("[WS Auth] Access granted. Write permission: " + canWrite);
                
            } catch (NumberFormatException e) {
                System.out.println("[WS Auth] Invalid docId format: " + docIdStr);
                // Invalid docId format
                return false;
            }

            return true;
        } catch (Exception e) {
            System.out.println("[WS Auth] Exception: " + e.getMessage());
            e.printStackTrace();
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
    }
}
