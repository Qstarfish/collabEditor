package com.collab.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.collab.entity.Role;
import com.collab.mapper.RoleMapper;
import com.collab.service.RoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements RoleService {

    @Autowired
    private RoleMapper roleMapper;

    @Override
    @Transactional
    public void assignRole(Long userId, Long roleId) {
        // Simple impl using raw query for join table since we didn't map it to Entity
        // In real world, create UserRole entity
        roleMapper.insertUserRole(userId, roleId);
    }

    @Override
    public List<Role> getUserRoles(Long userId) {
        return roleMapper.selectRolesByUserId(userId);
    }
}
