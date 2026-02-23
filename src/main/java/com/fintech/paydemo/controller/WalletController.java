package com.fintech.paydemo.controller;

import com.fintech.paydemo.dto.request.AddMoneyRequest;
import com.fintech.paydemo.dto.response.ApiResponse;
import com.fintech.paydemo.dto.response.TransactionResponse;
import com.fintech.paydemo.dto.response.WalletResponse;
import com.fintech.paydemo.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
@Tag(name = "Wallet", description = "Wallet balance and top-up operations")
public class WalletController {

    private final WalletService walletService;

    @GetMapping
    @Operation(summary = "Get current user's wallet balance")
    public ResponseEntity<ApiResponse<WalletResponse>> getWallet() {
        WalletResponse response = walletService.getWallet();
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/add-money")
    @Operation(summary = "Add money to wallet")
    public ResponseEntity<ApiResponse<TransactionResponse>> addMoney(@Valid @RequestBody AddMoneyRequest request) {
        TransactionResponse response = walletService.addMoney(request);
        return ResponseEntity.ok(ApiResponse.success("Money added successfully", response));
    }
}
