package com.collab.config;

import com.collab.entity.OperationLog;
import com.collab.mapper.OperationLogMapper;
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

@Aspect
@Component
public class LogAspect {

    @Autowired
    private OperationLogMapper operationLogMapper;

    @Autowired
    private JwtUtils jwtUtils;

    @Around("@annotation(com.collab.config.LogOperation)")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        long beginTime = System.currentTimeMillis();
        Object result = point.proceed();
        long time = System.currentTimeMillis() - beginTime;

        saveLog(point, time);

        return result;
    }

    private void saveLog(ProceedingJoinPoint point, long time) {
        MethodSignature signature = (MethodSignature) point.getSignature();
        Method method = signature.getMethod();

        OperationLog log = new OperationLog();
        LogOperation annotation = method.getAnnotation(LogOperation.class);
        if (annotation != null) {
            log.setOperation(annotation.value());
        }

        // Request info
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            HttpServletRequest request = attributes.getRequest();
            log.setMethod(request.getMethod());
            log.setIp(request.getRemoteAddr());

            String token = request.getHeader("Authorization");
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
                try {
                    Long userId = jwtUtils.getUserIdFromToken(token);
                    String username = jwtUtils.extractClaims(token).get("username", String.class);
                    log.setUserId(userId);
                    log.setUsername(username);
                } catch (Exception e) {
                    // ignore if token invalid
                }
            }
        }

        // Params
        Object[] args = point.getArgs();
        if (args.length > 0) {
            try {
                // Simple param to string, real world use JSON
                log.setParams(args[0].toString());
            } catch (Exception e) {}
        }

        log.setTime(time);
        operationLogMapper.insert(log);
    }
}
