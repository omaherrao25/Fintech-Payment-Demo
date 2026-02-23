package com.fintech.paydemo.controller;

import com.fintech.paydemo.annotation.RateLimit;
import com.fintech.paydemo.dto.request.SendMoneyRequest;
import com.fintech.paydemo.dto.response.ApiResponse;
import com.fintech.paydemo.dto.response.TransactionResponse;
import com.fintech.paydemo.model.enums.TransactionStatus;
import com.fintech.paydemo.model.enums.TransactionType;
import com.fintech.paydemo.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/transfer")
@RequiredArgsConstructor
@Tag(name = "Transfer", description = "P2P money transfers and transaction history")
public class TransferController {

    private final TransferService transferService;

    @PostMapping("/send")
    @Operation(summary = "Send money to another user")
    @RateLimit(requests = 10, durationSeconds = 60)
    public ResponseEntity<ApiResponse<TransactionResponse>> sendMoney(@Valid @RequestBody SendMoneyRequest request) {
        TransactionResponse response = transferService.sendMoney(request);
        return ResponseEntity.ok(ApiResponse.success("Transfer successful", response));
    }

    @GetMapping("/history")
    @Operation(summary = "Get transaction history with filters")
    @RateLimit(requests = 30, durationSeconds = 60)
    public ResponseEntity<ApiResponse<Page<TransactionResponse>>> getHistory(
            @RequestParam(required = false) TransactionType type,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @PageableDefault(size = 20) Pageable pageable) {
        Page<TransactionResponse> history = transferService.getTransactionHistory(type, status, from, to, pageable);
        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @GetMapping("/{referenceId}/status")
    @Operation(summary = "Get transaction status by reference ID")
    public ResponseEntity<ApiResponse<TransactionResponse>> getStatus(@PathVariable UUID referenceId) {
        TransactionResponse response = transferService.getTransactionStatus(referenceId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
