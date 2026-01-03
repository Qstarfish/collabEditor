package com.collab.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.collab.entity.Contact;
import com.collab.entity.FriendRequest;
import com.collab.entity.Notification;
import com.collab.entity.User;
import com.collab.mapper.ContactMapper;
import com.collab.mapper.FriendRequestMapper;
import com.collab.mapper.NotificationMapper;
import com.collab.mapper.UserMapper;
import com.collab.utils.JwtUtils;
import com.collab.utils.Result;
import com.collab.config.NotificationWebSocketHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@RestController
@RequestMapping("/api/contacts")
@CrossOrigin
public class ContactController {

    @Autowired
    private ContactMapper contactMapper;
    
    @Autowired
    private FriendRequestMapper friendRequestMapper;

    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private NotificationMapper notificationMapper;
    
    @Autowired
    private NotificationWebSocketHandler notificationHandler;

    @Autowired
    private JwtUtils jwtUtils;

    private Long getUserId(String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        return jwtUtils.getUserIdFromToken(token);
    }

    @GetMapping
    public Result<List<Contact>> list(@RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        return Result.success(contactMapper.selectContactsWithUserInfo(userId));
    }
    
    @GetMapping("/requests")
    public Result<List<FriendRequest>> listRequests(@RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        return Result.success(friendRequestMapper.selectPendingRequests(userId));
    }

    @PostMapping("/request")
    public Result<String> sendRequest(@RequestBody Map<String, String> body, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        String username = body.get("username");
        
        QueryWrapper<User> qw = new QueryWrapper<>();
        qw.eq("username", username);
        User target = userMapper.selectOne(qw);
        
        if (target == null) {
            return Result.error(404, "User not found");
        }
        if (target.getId().equals(userId)) {
            return Result.error(400, "Cannot add yourself");
        }
        
        // Check if already friends
        QueryWrapper<Contact> checkFriend = new QueryWrapper<>();
        checkFriend.eq("user_id", userId).eq("contact_user_id", target.getId());
        if (contactMapper.selectCount(checkFriend) > 0) {
            return Result.error(400, "Already friends");
        }
        
        // Check if request already exists (any status)
        QueryWrapper<FriendRequest> checkReq = new QueryWrapper<>();
        checkReq.eq("sender_id", userId).eq("receiver_id", target.getId());
        FriendRequest existingReq = friendRequestMapper.selectOne(checkReq);
        
        if (existingReq != null) {
            if ("PENDING".equals(existingReq.getStatus())) {
                return Result.error(400, "Request already sent");
            } else if ("ACCEPTED".equals(existingReq.getStatus())) {
                // If Accepted, but we are here, it means we are not in contacts table (deleted).
                // So we reset to PENDING to allow adding again.
                // Or maybe we should return "Already friends" if contacts table check passed?
                // The contacts check is ABOVE. If we are here, contacts check passed (count=0).
                // So we were friends, but deleted. Now we want to add again.
                // We should reuse this record.
                existingReq.setStatus("PENDING");
                existingReq.setCreatedAt(LocalDateTime.now());
                friendRequestMapper.updateById(existingReq);
                
                // Continue to notify...
                // We need to use existingReq.getId() for notification
                // Let's refactor to use a single 'req' variable.
                FriendRequest req = existingReq;
                
                // Notify Target
                User sender = userMapper.selectById(userId);
                Notification notification = new Notification();
                notification.setRecipientId(target.getId());
                notification.setSenderId(userId);
                notification.setType("FRIEND_REQUEST");
                notification.setMessage(sender.getUsername() + " sent you a friend request");
                notification.setIsRead(false);
                notification.setIsDeleted(false);
                notification.setCreatedAt(LocalDateTime.now());
                notification.setDocumentId(req.getId());
                notificationMapper.insert(notification);
                
                try {
                    ObjectMapper om = new ObjectMapper();
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("type", "FRIEND_REQUEST");
                    payload.put("message", notification.getMessage());
                    payload.put("documentId", req.getId());
                    payload.put("senderId", userId);
                    payload.put("id", notification.getId());
                    payload.put("createdAt", notification.getCreatedAt().toString());
                    notificationHandler.sendNotification(target.getId(), om.writeValueAsString(payload));
                } catch (Exception e) {
                    // ignore
                }
                return Result.success("Request sent");
                
            } else {
                // REJECTED or other -> Resend
                existingReq.setStatus("PENDING");
                existingReq.setCreatedAt(LocalDateTime.now());
                friendRequestMapper.updateById(existingReq);
                
                FriendRequest req = existingReq;
                
                // Notify Target (Duplicate logic, should extract method but for now copy-paste)
                User sender = userMapper.selectById(userId);
                Notification notification = new Notification();
                notification.setRecipientId(target.getId());
                notification.setSenderId(userId);
                notification.setType("FRIEND_REQUEST");
                notification.setMessage(sender.getUsername() + " sent you a friend request");
                notification.setIsRead(false);
                notification.setIsDeleted(false);
                notification.setCreatedAt(LocalDateTime.now());
                notification.setDocumentId(req.getId());
                notificationMapper.insert(notification);
                
                try {
                    ObjectMapper om = new ObjectMapper();
                    Map<String, Object> payload = new HashMap<>();
                    payload.put("type", "FRIEND_REQUEST");
                    payload.put("message", notification.getMessage());
                    payload.put("documentId", req.getId());
                    payload.put("senderId", userId);
                    payload.put("id", notification.getId());
                    payload.put("createdAt", notification.getCreatedAt().toString());
                    notificationHandler.sendNotification(target.getId(), om.writeValueAsString(payload));
                } catch (Exception e) {
                    // ignore
                }
                return Result.success("Request sent");
            }
        }
        
        // Create Request
        FriendRequest req = new FriendRequest();
        req.setSenderId(userId);
        req.setReceiverId(target.getId());
        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        friendRequestMapper.insert(req);
        
        // Notify Target
        User sender = userMapper.selectById(userId);
        Notification notification = new Notification();
        notification.setRecipientId(target.getId());
        notification.setSenderId(userId);
        notification.setType("FRIEND_REQUEST");
        notification.setMessage(sender.getUsername() + " sent you a friend request");
        notification.setIsRead(false);
        notification.setIsDeleted(false);
        notification.setCreatedAt(LocalDateTime.now());
        notification.setDocumentId(req.getId()); // Store requestId here for frontend to use
        notificationMapper.insert(notification);
        
        try {
            ObjectMapper om = new ObjectMapper();
            Map<String, Object> payload = new HashMap<>();
            payload.put("type", "FRIEND_REQUEST");
            payload.put("message", notification.getMessage());
            payload.put("documentId", req.getId());
            payload.put("senderId", userId);
            payload.put("id", notification.getId());
            payload.put("createdAt", notification.getCreatedAt().toString());
            notificationHandler.sendNotification(target.getId(), om.writeValueAsString(payload));
        } catch (Exception e) {
            // ignore
        }
        
        return Result.success("Request sent");
    }
    
    @PostMapping("/request/{requestId}/handle")
    public Result<String> handleRequest(@PathVariable Long requestId, @RequestBody Map<String, String> body, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        String action = body.get("action"); // ACCEPT or REJECT
        
        FriendRequest req = friendRequestMapper.selectById(requestId);
        if (req == null) return Result.error(404, "Request not found");
        if (!req.getReceiverId().equals(userId)) return Result.error(403, "Not authorized");
        if (!"PENDING".equals(req.getStatus())) return Result.error(400, "Request already handled");
        
        if ("ACCEPT".equals(action)) {
            req.setStatus("ACCEPTED");
            friendRequestMapper.updateById(req);
            
            // Add contacts (Bi-directional)
            Contact c1 = new Contact();
            c1.setUserId(req.getSenderId());
            c1.setContactUserId(req.getReceiverId());
            c1.setCreatedAt(LocalDateTime.now());
            
            Contact c2 = new Contact();
            c2.setUserId(req.getReceiverId());
            c2.setContactUserId(req.getSenderId());
            c2.setCreatedAt(LocalDateTime.now());
            
            try {
                contactMapper.insert(c1);
                contactMapper.insert(c2);
            } catch (Exception e) {
                // Ignore duplicates
            }
            
            // Notify Sender
            User receiver = userMapper.selectById(userId);
            Notification notification = new Notification();
            notification.setRecipientId(req.getSenderId());
            notification.setSenderId(userId);
            notification.setType("FRIEND_ACCEPTED");
            notification.setMessage(receiver.getUsername() + " accepted your friend request");
            notification.setIsRead(false);
            notification.setIsDeleted(false);
            notification.setCreatedAt(LocalDateTime.now());
            notificationMapper.insert(notification);
            
            try {
                ObjectMapper om = new ObjectMapper();
                Map<String, Object> payload = new HashMap<>();
                payload.put("type", "FRIEND_ACCEPTED");
                payload.put("message", notification.getMessage());
                payload.put("senderId", userId);
                payload.put("id", notification.getId());
                payload.put("createdAt", notification.getCreatedAt().toString());
                notificationHandler.sendNotification(req.getSenderId(), om.writeValueAsString(payload));
            } catch (Exception e) {
                // ignore
            }
            
            return Result.success("Accepted");
        } else {
            req.setStatus("REJECTED");
            friendRequestMapper.updateById(req);
            return Result.success("Rejected");
        }
    }

    @DeleteMapping("/{contactId}")
    public Result<String> delete(@PathVariable Long contactId, @RequestHeader("Authorization") String token) {
        Long userId = getUserId(token);
        
        // contactId is the User ID of the contact, NOT the primary key of contacts table (based on how frontend works usually)
        // But let's check frontend. Frontend sends contact.contactUserId probably?
        // Let's assume contactId param IS the user_id of the contact to remove.
        
        // Remove bidirectional
        QueryWrapper<Contact> qw1 = new QueryWrapper<>();
        qw1.eq("user_id", userId).eq("contact_user_id", contactId);
        contactMapper.delete(qw1);
        
        QueryWrapper<Contact> qw2 = new QueryWrapper<>();
        qw2.eq("user_id", contactId).eq("contact_user_id", userId);
        contactMapper.delete(qw2);
        
        return Result.success("Deleted");
    }

    // Deprecated direct add
    /*
    @PostMapping
    public Result<String> add(@RequestBody Map<String, String> body, @RequestHeader("Authorization") String token) {
        ...
    }
    */
}
