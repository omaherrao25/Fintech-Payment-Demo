package com.fintech.paydemo.controller;

import com.fintech.paydemo.dto.request.UpdateDailyLimitRequest;
import com.fintech.paydemo.dto.request.UpdateUserStatusRequest;
import com.fintech.paydemo.dto.response.*;
import com.fintech.paydemo.model.entity.AuditLog;
import com.fintech.paydemo.model.enums.AuditAction;
import com.fintech.paydemo.model.enums.TransactionStatus;
import com.fintech.paydemo.repository.TransactionRepository;
import com.fintech.paydemo.repository.UserRepository;
import com.fintech.paydemo.service.AuditService;
import com.fintech.paydemo.service.UserService;
import com.fintech.paydemo.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Admin management endpoints")
public class AdminController {

    private final UserService userService;
    private final AuditService auditService;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;

    @GetMapping("/users")
    @Operation(summary = "Get all users (paginated)")
    public ResponseEntity<ApiResponse<Page<UserResponse>>> getUsers(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(userService.getAllUsers(pageable)));
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "Get user by ID")
    public ResponseEntity<ApiResponse<UserResponse>> getUser(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(userService.getUserById(id)));
    }

    @PutMapping("/users/{id}/status")
    @Operation(summary = "Activate or deactivate a user")
    public ResponseEntity<ApiResponse<UserResponse>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserStatusRequest request) {
        UserResponse response = userService.updateUserStatus(id, request.getActive());
        return ResponseEntity.ok(ApiResponse.success("User status updated", response));
    }

    @PutMapping("/users/{id}/daily-limit")
    @Operation(summary = "Update user's daily transfer limit")
    public ResponseEntity<ApiResponse<UserResponse>> updateDailyLimit(
            @PathVariable Long id,
            @Valid @RequestBody UpdateDailyLimitRequest request) {
        UserResponse response = userService.updateDailyLimit(id, request.getDailyLimit());
        return ResponseEntity.ok(ApiResponse.success("Daily limit updated", response));
    }

    @GetMapping("/transactions")
    @Operation(summary = "Get all transactions (paginated)")
    public ResponseEntity<ApiResponse<Page<TransactionResponse>>> getTransactions(
            @PageableDefault(size = 20) Pageable pageable) {
        Page<TransactionResponse> transactions = transactionRepository
                .findAllByOrderByCreatedAtDesc(pageable)
                .map(WalletService::mapToTransactionResponse);
        return ResponseEntity.ok(ApiResponse.success(transactions));
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "Get audit logs with filters")
    public ResponseEntity<ApiResponse<Page<AuditLogResponse>>> getAuditLogs(
            @RequestParam(required = false) AuditAction action,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<AuditLogResponse> logs = auditService.getAuditLogs(action, userId, from, to, pageable)
                .map(this::mapToAuditLogResponse);
        return ResponseEntity.ok(ApiResponse.success(logs));
    }

    @GetMapping("/dashboard/stats")
    @Operation(summary = "Get dashboard statistics")
    public ResponseEntity<ApiResponse<DashboardStatsResponse>> getDashboardStats() {
        DashboardStatsResponse stats = DashboardStatsResponse.builder()
                .totalUsers(userRepository.count())
                .activeUsers(userRepository.countByActive(true))
                .totalTransactions(transactionRepository.count())
                .completedTransactions(transactionRepository.countByStatus(TransactionStatus.COMPLETED))
                .failedTransactions(transactionRepository.countByStatus(TransactionStatus.FAILED))
                .totalTransactionVolume(transactionRepository.sumCompletedTransactionAmounts())
                .build();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    private AuditLogResponse mapToAuditLogResponse(AuditLog auditLog) {
        return AuditLogResponse.builder()
                .id(auditLog.getId())
                .userId(auditLog.getUserId())
                .action(auditLog.getAction().name())
                .entityType(auditLog.getEntityType())
                .entityId(auditLog.getEntityId())
                .oldValue(auditLog.getOldValue())
                .newValue(auditLog.getNewValue())
                .ipAddress(auditLog.getIpAddress())
                .createdAt(auditLog.getCreatedAt())
                .build();
    }
}
