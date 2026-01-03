package com.collab.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.collab.dto.LoginDTO;
import com.collab.dto.RegisterDTO;
import com.collab.dto.user.UpdateProfileDTO;
import com.collab.entity.User;
import com.collab.mapper.UserMapper;
import com.collab.service.UserService;
import com.collab.utils.JwtUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Override
    public User register(RegisterDTO dto) {
        // Validate either email or phone is present
        if ((dto.getEmail() == null || dto.getEmail().isEmpty()) && (dto.getPhone() == null || dto.getPhone().isEmpty())) {
            throw new RuntimeException("Either email or phone is required");
        }

        // Check if username exists
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", dto.getUsername());
        if (count(queryWrapper) > 0) {
            throw new RuntimeException("Username already exists");
        }
        
        // Check if email exists
        if (dto.getEmail() != null && !dto.getEmail().isEmpty()) {
            QueryWrapper<User> emailWrapper = new QueryWrapper<>();
            emailWrapper.eq("email", dto.getEmail());
            if (count(emailWrapper) > 0) {
                throw new RuntimeException("Email already exists");
            }
        }

        // Check if phone exists
        if (dto.getPhone() != null && !dto.getPhone().isEmpty()) {
            QueryWrapper<User> phoneWrapper = new QueryWrapper<>();
            phoneWrapper.eq("phone", dto.getPhone());
            if (count(phoneWrapper) > 0) {
                throw new RuntimeException("Phone already exists");
            }
        }

        User user = new User();
        user.setUsername(dto.getUsername());
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        // Hash password
        String hashedPassword = BCrypt.hashpw(dto.getPassword(), BCrypt.gensalt());
        user.setPassword(hashedPassword);

        save(user);
        return user;
    }

    @Override
    public String login(LoginDTO dto) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", dto.getUsername());
        User user = getOne(queryWrapper);

        if (user == null) {
            throw new RuntimeException("User not found");
        }

        if (!BCrypt.checkpw(dto.getPassword(), user.getPassword())) {
            throw new RuntimeException("Invalid password");
        }

        return jwtUtils.generateToken(user.getId(), user.getUsername());
    }

    @Override
    public String forgotPassword(String email) {
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("email", email);
        User user = getOne(queryWrapper);
        if (user == null) {
            throw new RuntimeException("Email not registered");
        }

        String token = UUID.randomUUID().toString();
        // Store token in Redis for 15 minutes
        redisTemplate.opsForValue().set("pwd_reset:" + token, email, 15, TimeUnit.MINUTES);

        // In a real app, send this token via email
        // For now, return it
        return token;
    }

    @Override
    public void resetPassword(String token, String newPassword) {
        String email = redisTemplate.opsForValue().get("pwd_reset:" + token);
        if (email == null) {
            throw new RuntimeException("Invalid or expired token");
        }

        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("email", email);
        User user = getOne(queryWrapper);
        if (user == null) {
            throw new RuntimeException("User not found");
        }

        String hashedPassword = BCrypt.hashpw(newPassword, BCrypt.gensalt());
        user.setPassword(hashedPassword);
        updateById(user);

        redisTemplate.delete("pwd_reset:" + token);
    }

    @Override
    public User updateProfile(Long userId, UpdateProfileDTO dto) {
        User user = getById(userId);
        if (user == null) {
            throw new RuntimeException("User not found");
        }

        // Check email uniqueness if changed
        if (dto.getEmail() != null && !dto.getEmail().equals(user.getEmail())) {
            QueryWrapper<User> emailWrapper = new QueryWrapper<>();
            emailWrapper.eq("email", dto.getEmail());
            // Exclude current user from check? No, uniqueness is global.
            // But if I check existence, it shouldn't be ME. 
            // Actually, if it equals user.getEmail(), we skipped this block.
            // So here we are changing to a NEW email.
            if (count(emailWrapper) > 0) {
                throw new RuntimeException("Email already exists");
            }
            user.setEmail(dto.getEmail());
        }

        // Check phone uniqueness if changed
        if (dto.getPhone() != null && !dto.getPhone().equals(user.getPhone())) {
            QueryWrapper<User> phoneWrapper = new QueryWrapper<>();
            phoneWrapper.eq("phone", dto.getPhone());
            if (count(phoneWrapper) > 0) {
                throw new RuntimeException("Phone already exists");
            }
            user.setPhone(dto.getPhone());
        }

        if (dto.getAvatar() != null) user.setAvatar(dto.getAvatar());

        updateById(user);
        return user;
    }
}
