package com.collab.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.collab.entity.Role;
import java.util.List;

public interface RoleService extends IService<Role> {
    void assignRole(Long userId, Long roleId);
    List<Role> getUserRoles(Long userId);
}
