package com.arknights.wiki.aop;

import com.arknights.wiki.entity.SysOperationLog;
import com.arknights.wiki.mapper.SysOperationLogMapper;
import com.arknights.wiki.security.LoginUser;
import com.arknights.wiki.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作日志切面：环绕目标方法，记录耗时与结果。
 *
 * <p>日志写入失败只告警、不抛异常——审计日志绝不能反过来把业务打挂。</p>
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperationLogAspect {

    private static final int MAX_PARAM_LENGTH = 2000;
    private static final int MAX_ERROR_LENGTH = 500;

    private final SysOperationLogMapper logMapper;

    @Around("@annotation(logOperation)")
    public Object around(ProceedingJoinPoint joinPoint, LogOperation logOperation) throws Throwable {
        long start = System.currentTimeMillis();
        boolean success = true;
        String errorMsg = null;
        try {
            return joinPoint.proceed();
        } catch (Throwable e) {
            success = false;
            errorMsg = e.getMessage();
            throw e;
        } finally {
            record(joinPoint, logOperation, System.currentTimeMillis() - start, success, errorMsg);
        }
    }

    private void record(ProceedingJoinPoint joinPoint, LogOperation logOperation,
                        long costMs, boolean success, String errorMsg) {
        try {
            SysOperationLog entity = new SysOperationLog();
            LoginUser user = UserContext.get();
            if (user != null) {
                entity.setUserId(user.getId());
                entity.setUsername(user.getUsername());
            }
            entity.setModule(joinPoint.getSignature().getDeclaringType().getSimpleName());
            entity.setOperation(logOperation.value());
            entity.setCostMs(costMs);
            entity.setSuccess(success ? 1 : 0);
            entity.setErrorMsg(truncate(errorMsg, MAX_ERROR_LENGTH));

            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
                HttpServletRequest request = attributes.getRequest();
                entity.setMethod(request.getMethod());
                entity.setRequestUri(request.getRequestURI());
                entity.setIp(clientIp(request));
                entity.setRequestParam(truncate(buildParams(joinPoint), MAX_PARAM_LENGTH));
            }
            logMapper.insert(entity);
        } catch (Exception e) {
            // 日志落库失败不影响业务，只记录告警
            log.warn("操作日志写入失败: {}", e.getMessage());
        }
    }

    private String buildParams(ProceedingJoinPoint joinPoint) {
        StringBuilder sb = new StringBuilder();
        for (Object arg : joinPoint.getArgs()) {
            if (arg == null) {
                continue;
            }
            String text = arg.toString();
            // 避免把密码等敏感内容写进日志
            if (text.contains("password") || text.contains("Password")) {
                sb.append("[已脱敏]");
            } else {
                sb.append(text);
            }
            sb.append("; ");
        }
        return sb.toString();
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return null;
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
