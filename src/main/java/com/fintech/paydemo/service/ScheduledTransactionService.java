package com.fintech.paydemo.service;

import com.fintech.paydemo.dto.request.CreateScheduledTransactionRequest;
import com.fintech.paydemo.dto.response.ScheduledTransactionResponse;
import com.fintech.paydemo.exception.ResourceNotFoundException;
import com.fintech.paydemo.model.entity.ScheduledTransaction;
import com.fintech.paydemo.model.entity.User;
import com.fintech.paydemo.model.enums.ScheduledTransactionStatus;
import com.fintech.paydemo.repository.ScheduledTransactionRepository;
import com.fintech.paydemo.repository.UserRepository;
import com.fintech.paydemo.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ScheduledTransactionService {

    private final ScheduledTransactionRepository scheduledTransactionRepository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;

    @Transactional
    public ScheduledTransactionResponse create(CreateScheduledTransactionRequest request) {
        User sender = securityUtils.getCurrentUser();
        User receiver = userRepository.findByEmail(request.getReceiverEmail())
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found: " + request.getReceiverEmail()));

        ScheduledTransaction scheduled = ScheduledTransaction.builder()
                .sender(sender)
                .receiver(receiver)
                .amount(request.getAmount())
                .description(request.getDescription())
                .nextExecution(request.getNextExecution())
                .recurring(request.isRecurring())
                .cronExpression(request.getCronExpression())
                .status(ScheduledTransactionStatus.ACTIVE)
                .build();
        scheduled = scheduledTransactionRepository.save(scheduled);
        return mapToResponse(scheduled);
    }

    @Transactional(readOnly = true)
    public Page<ScheduledTransactionResponse> getScheduledTransactions(Pageable pageable) {
        Long userId = securityUtils.getCurrentUserId();
        return scheduledTransactionRepository.findBySenderIdOrderByNextExecutionAsc(userId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional
    public void cancel(Long id) {
        ScheduledTransaction scheduled = scheduledTransactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheduled transaction not found: " + id));

        Long currentUserId = securityUtils.getCurrentUserId();
        if (!scheduled.getSender().getId().equals(currentUserId)) {
            throw new ResourceNotFoundException("Scheduled transaction not found: " + id);
        }

        scheduled.setStatus(ScheduledTransactionStatus.CANCELLED);
        scheduledTransactionRepository.save(scheduled);
    }

    public ScheduledTransactionResponse mapToResponse(ScheduledTransaction st) {
        return ScheduledTransactionResponse.builder()
                .id(st.getId())
                .senderEmail(st.getSender().getEmail())
                .receiverEmail(st.getReceiver().getEmail())
                .amount(st.getAmount())
                .description(st.getDescription())
                .cronExpression(st.getCronExpression())
                .nextExecution(st.getNextExecution())
                .status(st.getStatus().name())
                .recurring(st.isRecurring())
                .createdAt(st.getCreatedAt())
                .build();
    }
}
