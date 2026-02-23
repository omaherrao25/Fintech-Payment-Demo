package com.fintech.paydemo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private Long id;
    private String email;
    private String fullName;
    private String phone;
    private String role;
    private boolean active;
    private BigDecimal dailyTransferLimit;
    private BigDecimal dailyTransferred;
    private BigDecimal walletBalance;
    private LocalDateTime createdAt;
}
