package com.fintech.paydemo.service;

import com.fintech.paydemo.dto.request.AddMoneyRequest;
import com.fintech.paydemo.dto.response.TransactionResponse;
import com.fintech.paydemo.dto.response.WalletResponse;
import com.fintech.paydemo.exception.ResourceNotFoundException;
import com.fintech.paydemo.model.entity.Transaction;
import com.fintech.paydemo.model.entity.User;
import com.fintech.paydemo.model.entity.Wallet;
import com.fintech.paydemo.model.enums.TransactionStatus;
import com.fintech.paydemo.model.enums.TransactionType;
import com.fintech.paydemo.repository.TransactionRepository;
import com.fintech.paydemo.repository.WalletRepository;
import com.fintech.paydemo.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final SecurityUtils securityUtils;

    @Transactional(readOnly = true)
    public WalletResponse getWallet() {
        User user = securityUtils.getCurrentUser();
        Wallet wallet = walletRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        return WalletResponse.builder()
                .id(wallet.getId())
                .balance(wallet.getBalance())
                .currency(wallet.getCurrency())
                .ownerName(user.getFullName())
                .ownerEmail(user.getEmail())
                .build();
    }

    @Transactional
    public TransactionResponse addMoney(AddMoneyRequest request) {
        User user = securityUtils.getCurrentUser();

        // Pessimistic lock on wallet
        Wallet wallet = walletRepository.findByUserIdWithLock(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet not found"));

        wallet.setBalance(wallet.getBalance().add(request.getAmount()));
        walletRepository.save(wallet);

        Transaction transaction = Transaction.builder()
                .receiver(user)
                .amount(request.getAmount())
                .type(TransactionType.ADD_MONEY)
                .status(TransactionStatus.COMPLETED)
                .description(request.getDescription() != null ? request.getDescription() : "Money added to wallet")
                .build();
        transaction = transactionRepository.save(transaction);

        return mapToTransactionResponse(transaction);
    }

    public static TransactionResponse mapToTransactionResponse(Transaction transaction) {
        return TransactionResponse.builder()
                .id(transaction.getId())
                .referenceId(transaction.getReferenceId())
                .senderEmail(transaction.getSender() != null ? transaction.getSender().getEmail() : null)
                .senderName(transaction.getSender() != null ? transaction.getSender().getFullName() : null)
                .receiverEmail(transaction.getReceiver() != null ? transaction.getReceiver().getEmail() : null)
                .receiverName(transaction.getReceiver() != null ? transaction.getReceiver().getFullName() : null)
                .amount(transaction.getAmount())
                .type(transaction.getType().name())
                .status(transaction.getStatus().name())
                .description(transaction.getDescription())
                .createdAt(transaction.getCreatedAt())
                .build();
    }
}
