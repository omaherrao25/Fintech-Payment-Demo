package com.fintech.paydemo.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatsResponse {
    private long totalUsers;
    private long activeUsers;
    private long totalTransactions;
    private long completedTransactions;
    private long failedTransactions;
    private BigDecimal totalTransactionVolume;
}
