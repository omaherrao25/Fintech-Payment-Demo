package com.fintech.paydemo.service;

import com.fintech.paydemo.model.entity.AuditLog;
import com.fintech.paydemo.model.enums.AuditAction;
import com.fintech.paydemo.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(Long userId, AuditAction action, String entityType,
                    Long entityId, String oldValue, String newValue, String ipAddress) {
        try {
            AuditLog auditLog = AuditLog.builder()
                    .userId(userId)
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .oldValue(oldValue)
                    .newValue(newValue)
                    .ipAddress(ipAddress)
                    .build();
            auditLogRepository.save(auditLog);
        } catch (Exception e) {
            log.error("Failed to save audit log: action={}, userId={}", action, userId, e);
        }
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> getAuditLogs(AuditAction action, Long userId,
                                        LocalDateTime from, LocalDateTime to, Pageable pageable) {
        return auditLogRepository.findFiltered(action, userId, from, to, pageable);
    }
}
