package com.fintech.paydemo.service;

import com.fintech.paydemo.dto.request.SendMoneyRequest;
import com.fintech.paydemo.dto.response.TransactionResponse;
import com.fintech.paydemo.exception.*;
import com.fintech.paydemo.model.entity.Transaction;
import com.fintech.paydemo.model.entity.User;
import com.fintech.paydemo.model.entity.Wallet;
import com.fintech.paydemo.model.enums.TransactionStatus;
import com.fintech.paydemo.model.enums.TransactionType;
import com.fintech.paydemo.repository.TransactionRepository;
import com.fintech.paydemo.repository.UserRepository;
import com.fintech.paydemo.repository.WalletRepository;
import com.fintech.paydemo.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TransferService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;
    private final NotificationService notificationService;

    @Transactional
    public TransactionResponse sendMoney(SendMoneyRequest request) {
        User sender = securityUtils.getCurrentUser();
        User receiver = userRepository.findByEmail(request.getReceiverEmail())
                .orElseThrow(() -> new ResourceNotFoundException("Receiver not found: " + request.getReceiverEmail()));

        // Validate
        if (sender.getId().equals(receiver.getId())) {
            throw new SelfTransferException("Cannot transfer money to yourself");
        }
        if (!sender.isActive()) {
            throw new UserNotActiveException("Your account is deactivated");
        }
        if (!receiver.isActive()) {
            throw new UserNotActiveException("Receiver account is deactivated");
        }

        // Check daily limit
        BigDecimal newDailyTotal = sender.getDailyTransferred().add(request.getAmount());
        if (newDailyTotal.compareTo(sender.getDailyTransferLimit()) > 0) {
            throw new DailyLimitExceededException(
                    String.format("Daily transfer limit exceeded. Limit: %s, Already transferred: %s, Requested: %s",
                            sender.getDailyTransferLimit(), sender.getDailyTransferred(), request.getAmount()));
        }

        // Create pending transaction
        Transaction transaction = Transaction.builder()
                .sender(sender)
                .receiver(receiver)
                .amount(request.getAmount())
                .type(TransactionType.TRANSFER)
                .status(TransactionStatus.PENDING)
                .description(request.getDescription())
                .build();
        transaction = transactionRepository.save(transaction);

        try {
            // Lock ordering: always lock lower user ID first to prevent deadlocks
            Long firstId = Math.min(sender.getId(), receiver.getId());
            Long secondId = Math.max(sender.getId(), receiver.getId());

            Wallet firstWallet = walletRepository.findByUserIdWithLock(firstId)
                    .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + firstId));
            Wallet secondWallet = walletRepository.findByUserIdWithLock(secondId)
                    .orElseThrow(() -> new ResourceNotFoundException("Wallet not found for user: " + secondId));

            Wallet senderWallet = sender.getId().equals(firstId) ? firstWallet : secondWallet;
            Wallet receiverWallet = sender.getId().equals(firstId) ? secondWallet : firstWallet;

            // Balance check
            if (senderWallet.getBalance().compareTo(request.getAmount()) < 0) {
                transaction.setStatus(TransactionStatus.FAILED);
                transactionRepository.save(transaction);
                throw new InsufficientBalanceException(
                        String.format("Insufficient balance. Available: %s, Requested: %s",
                                senderWallet.getBalance(), request.getAmount()));
            }

            // Execute transfer
            senderWallet.setBalance(senderWallet.getBalance().subtract(request.getAmount()));
            receiverWallet.setBalance(receiverWallet.getBalance().add(request.getAmount()));

            walletRepository.save(senderWallet);
            walletRepository.save(receiverWallet);

            // Update daily transferred
            sender.setDailyTransferred(newDailyTotal);
            userRepository.save(sender);

            // Complete transaction
            transaction.setStatus(TransactionStatus.COMPLETED);
            transaction = transactionRepository.save(transaction);

            // Async notifications
            notificationService.notifyDebit(sender, receiver, request.getAmount(), transaction.getReferenceId());
            notificationService.notifyCredit(receiver, sender, request.getAmount(), transaction.getReferenceId());

            log.info("Transfer completed: {} -> {} amount={} ref={}",
                    sender.getEmail(), receiver.getEmail(), request.getAmount(), transaction.getReferenceId());

        } catch (InsufficientBalanceException e) {
            throw e;
        } catch (Exception e) {
            transaction.setStatus(TransactionStatus.FAILED);
            transactionRepository.save(transaction);
            log.error("Transfer failed: ref={}", transaction.getReferenceId(), e);
            throw e;
        }

        return WalletService.mapToTransactionResponse(transaction);
    }

    @Transactional(readOnly = true)
    public Page<TransactionResponse> getTransactionHistory(
            TransactionType type, TransactionStatus status,
            LocalDateTime from, LocalDateTime to, Pageable pageable) {
        Long userId = securityUtils.getCurrentUserId();
        return transactionRepository.findUserTransactions(userId, type, status, from, to, pageable)
                .map(WalletService::mapToTransactionResponse);
    }

    @Transactional(readOnly = true)
    public TransactionResponse getTransactionStatus(UUID referenceId) {
        Transaction transaction = transactionRepository.findByReferenceId(referenceId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found: " + referenceId));
        return WalletService.mapToTransactionResponse(transaction);
    }
}
