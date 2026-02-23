package com.fintech.paydemo.aspect;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fintech.paydemo.annotation.Auditable;
import com.fintech.paydemo.service.AuditService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditAspect {

    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @Around("@annotation(auditable)")
    public Object audit(ProceedingJoinPoint joinPoint, Auditable auditable) throws Throwable {
        Object result = joinPoint.proceed();

        try {
            Long userId = getCurrentUserId();
            String ipAddress = getClientIp();
            String newValue = result != null ? objectMapper.writeValueAsString(result) : null;

            auditService.log(
                    userId,
                    auditable.action(),
                    auditable.entityType(),
                    null,
                    null,
                    newValue,
                    ipAddress
            );
        } catch (Exception e) {
            log.warn("Audit logging failed for action: {}", auditable.action(), e);
        }

        return result;
    }

    private Long getCurrentUserId() {
        // We only log the username here; the AuditService can resolve to userId if needed
        return null;
    }

    private String getClientIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                HttpServletRequest request = attrs.getRequest();
                String forwarded = request.getHeader("X-Forwarded-For");
                return forwarded != null ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
            }
        } catch (Exception e) {
            log.debug("Could not determine client IP", e);
        }
        return null;
    }
}
