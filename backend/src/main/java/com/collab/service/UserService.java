package com.collab.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.collab.dto.LoginDTO;
import com.collab.dto.RegisterDTO;
import com.collab.dto.user.UpdateProfileDTO;
import com.collab.entity.User;

public interface UserService extends IService<User> {
    User register(RegisterDTO dto);
    String login(LoginDTO dto);
    String forgotPassword(String email);
    void resetPassword(String token, String newPassword);
    User updateProfile(Long userId, UpdateProfileDTO dto);
}
