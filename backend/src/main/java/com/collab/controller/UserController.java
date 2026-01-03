package com.collab.controller;

import com.collab.config.LogOperation;
import com.collab.dto.LoginDTO;
import com.collab.dto.RegisterDTO;
import com.collab.dto.user.UpdateProfileDTO;
import com.collab.entity.User;
import com.collab.service.UserService;
import com.collab.utils.JwtUtils;
import com.collab.utils.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@CrossOrigin
public class UserController {

    @Autowired
    private UserService userService;
    
    @Autowired
    private JwtUtils jwtUtils;

    @PostMapping("/register")
    public Result<User> register(@RequestBody RegisterDTO dto) {
        return Result.success(userService.register(dto));
    }

    @PostMapping("/login")
    @LogOperation("User Login")
    public Result<Map<String, String>> login(@RequestBody LoginDTO dto) {
        String token = userService.login(dto);
        Map<String, String> map = new HashMap<>();
        map.put("token", token);
        return Result.success(map);
    }

    @GetMapping("/profile")
    public Result<User> getProfile(@RequestHeader("Authorization") String token) {
        // Basic token extraction (Bearer ...)
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        Long userId = jwtUtils.getUserIdFromToken(token);
        return Result.success(userService.getById(userId));
    }

    @PostMapping("/forgot-password")
    public Result<String> forgotPassword(@RequestParam String email) {
        return Result.success(userService.forgotPassword(email));
    }

    @PostMapping("/reset-password")
    public Result<String> resetPassword(@RequestParam String token, @RequestParam String newPassword) {
        userService.resetPassword(token, newPassword);
        return Result.success("Password reset successfully");
    }

    @PutMapping("/profile")
    @LogOperation("Update Profile")
    public Result<User> updateProfile(@RequestBody UpdateProfileDTO dto, @RequestHeader("Authorization") String token) {
        if (token != null && token.startsWith("Bearer ")) {
            token = token.substring(7);
        }
        Long userId = jwtUtils.getUserIdFromToken(token);
        return Result.success(userService.updateProfile(userId, dto));
    }

    @PostMapping("/avatar")
    public Result<String> uploadAvatar(@RequestParam("file") MultipartFile file) {
        if (file.isEmpty()) {
            return Result.error(400, "File is empty");
        }

        try {
            // Ensure uploads directory exists
            String uploadsDir = System.getProperty("user.dir") + "/uploads/";
            File dir = new File(uploadsDir);
            if (!dir.exists()) {
                dir.mkdirs();
            }

            // Generate unique filename
            String originalFilename = file.getOriginalFilename();
            String ext = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                ext = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String filename = UUID.randomUUID().toString() + ext;

            // Save file
            File dest = new File(uploadsDir + filename);
            file.transferTo(dest);

            // Generate URL
            // Assuming the app is running on localhost:8080 (or whatever host)
            // We use relative path /uploads/filename which works if frontend proxies /api or hits same domain
            // But since frontend is on 3000 and backend on 8080, we need full URL or proxy.
            // Let's return full URL based on current request context.
            String fileUrl = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/uploads/")
                    .path(filename)
                    .toUriString();
            
            // However, our proxy setup in vite might not proxy /uploads.
            // It only proxies /api.
            // If we return http://localhost:8080/uploads/xxx, the frontend <img> src will load it directly.
            // This requires CORS if on different port, but usually <img> tags are fine with CORS (GET).
            // But to be safe, let's return the full URL.
            
            return Result.success(fileUrl);
        } catch (IOException e) {
            e.printStackTrace();
            return Result.error(500, "Upload failed");
        }
    }
}
