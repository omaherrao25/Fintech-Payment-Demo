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
public class ScheduledTransactionResponse {
    private Long id;
    private String senderEmail;
    private String receiverEmail;
    private BigDecimal amount;
    private String description;
    private String cronExpression;
    private LocalDateTime nextExecution;
    private String status;
    private boolean recurring;
    private LocalDateTime createdAt;
}
