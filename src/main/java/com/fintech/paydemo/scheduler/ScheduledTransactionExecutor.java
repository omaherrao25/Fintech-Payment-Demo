package com.fintech.paydemo.scheduler;

import com.fintech.paydemo.dto.request.SendMoneyRequest;
import com.fintech.paydemo.model.entity.ScheduledTransaction;
import com.fintech.paydemo.model.enums.ScheduledTransactionStatus;
import com.fintech.paydemo.repository.ScheduledTransactionRepository;
import com.fintech.paydemo.service.TransferService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.support.CronExpression;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class ScheduledTransactionExecutor {

    private final ScheduledTransactionRepository scheduledTransactionRepository;
    private final TransferService transferService;

    @Scheduled(fixedRate = 60000) // Run every minute
    public void executeScheduledTransactions() {
        List<ScheduledTransaction> dueTransactions = scheduledTransactionRepository
                .findByStatusAndNextExecutionBefore(ScheduledTransactionStatus.ACTIVE, LocalDateTime.now());

        for (ScheduledTransaction scheduled : dueTransactions) {
            try {
                // Set security context for the sender
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        new org.springframework.security.core.userdetails.User(
                                scheduled.getSender().getEmail(),
                                "",
                                List.of(new SimpleGrantedAuthority("ROLE_USER"))
                        ), null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
                SecurityContextHolder.getContext().setAuthentication(auth);

                SendMoneyRequest request = SendMoneyRequest.builder()
                        .receiverEmail(scheduled.getReceiver().getEmail())
                        .amount(scheduled.getAmount())
                        .description(scheduled.getDescription() != null ?
                                scheduled.getDescription() : "Scheduled payment")
                        .build();

                transferService.sendMoney(request);

                if (scheduled.isRecurring() && scheduled.getCronExpression() != null) {
                    CronExpression cron = CronExpression.parse(scheduled.getCronExpression());
                    LocalDateTime nextExecution = cron.next(LocalDateTime.now());
                    scheduled.setNextExecution(nextExecution);
                } else {
                    scheduled.setStatus(ScheduledTransactionStatus.COMPLETED);
                }
                scheduledTransactionRepository.save(scheduled);

                log.info("Executed scheduled transaction {} from {} to {}",
                        scheduled.getId(), scheduled.getSender().getEmail(),
                        scheduled.getReceiver().getEmail());

            } catch (Exception e) {
                log.error("Failed to execute scheduled transaction {}", scheduled.getId(), e);
            } finally {
                SecurityContextHolder.clearContext();
            }
        }
    }
}
