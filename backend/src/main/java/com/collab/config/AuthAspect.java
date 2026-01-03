package com.collab.config;

import com.collab.mapper.PermissionMapper;
import com.collab.utils.JwtUtils;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.List;

@Aspect
@Component
public class AuthAspect {

    @Autowired
    private JwtUtils jwtUtils;

    @Autowired
    private PermissionMapper permissionMapper;

    @Around("@annotation(com.collab.config.PreAuthorize)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();
        PreAuthorize annotation = method.getAnnotation(PreAuthorize.class);

        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            throw new RuntimeException("Request attributes null");
        }
        HttpServletRequest request = attributes.getRequest();
        String token = request.getHeader("Authorization");

        if (token == null || !token.startsWith("Bearer ")) {
            throw new RuntimeException("Unauthorized");
        }
        token = token.substring(7);
        Long userId = jwtUtils.getUserIdFromToken(token);

        if (!annotation.hasRole().isEmpty()) {
            List<String> roles = permissionMapper.selectRolesByUserId(userId);
            if (!roles.contains(annotation.hasRole())) {
                throw new RuntimeException("Access Denied: Requires Role " + annotation.hasRole());
            }
        }

        if (!annotation.hasPerm().isEmpty()) {
            List<String> perms = permissionMapper.selectPermsByUserId(userId);
            if (!perms.contains(annotation.hasPerm())) {
                throw new RuntimeException("Access Denied: Requires Permission " + annotation.hasPerm());
            }
        }

        return point.proceed();
    }
}
