package com.fintech.paydemo.controller;

import com.fintech.paydemo.dto.request.CreateScheduledTransactionRequest;
import com.fintech.paydemo.dto.response.ApiResponse;
import com.fintech.paydemo.dto.response.ScheduledTransactionResponse;
import com.fintech.paydemo.service.ScheduledTransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/scheduled-transactions")
@RequiredArgsConstructor
@Tag(name = "Scheduled Transactions", description = "Schedule future and recurring payments")
public class ScheduledTransactionController {

    private final ScheduledTransactionService scheduledTransactionService;

    @PostMapping
    @Operation(summary = "Create a scheduled transaction")
    public ResponseEntity<ApiResponse<ScheduledTransactionResponse>> create(
            @Valid @RequestBody CreateScheduledTransactionRequest request) {
        ScheduledTransactionResponse response = scheduledTransactionService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Scheduled transaction created", response));
    }

    @GetMapping
    @Operation(summary = "Get user's scheduled transactions")
    public ResponseEntity<ApiResponse<Page<ScheduledTransactionResponse>>> list(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(
                scheduledTransactionService.getScheduledTransactions(pageable)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancel a scheduled transaction")
    public ResponseEntity<ApiResponse<Void>> cancel(@PathVariable Long id) {
        scheduledTransactionService.cancel(id);
        return ResponseEntity.ok(ApiResponse.success("Scheduled transaction cancelled"));
    }
}
