package com.fintech.paydemo.service;

import com.fintech.paydemo.dto.response.NotificationResponse;
import com.fintech.paydemo.exception.ResourceNotFoundException;
import com.fintech.paydemo.model.entity.Notification;
import com.fintech.paydemo.model.entity.User;
import com.fintech.paydemo.model.enums.NotificationType;
import com.fintech.paydemo.repository.NotificationRepository;
import com.fintech.paydemo.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final SecurityUtils securityUtils;

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyDebit(User user, User receiver, BigDecimal amount, UUID referenceId) {
        try {
            Notification notification = Notification.builder()
                    .user(user)
                    .type(NotificationType.DEBIT)
                    .title("Money Sent")
                    .message(String.format("You sent ₹%s to %s. Ref: %s",
                            amount.toPlainString(), receiver.getFullName(), referenceId))
                    .build();
            notificationRepository.save(notification);
        } catch (Exception e) {
            log.error("Failed to create debit notification for user {}", user.getId(), e);
        }
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyCredit(User user, User sender, BigDecimal amount, UUID referenceId) {
        try {
            Notification notification = Notification.builder()
                    .user(user)
                    .type(NotificationType.CREDIT)
                    .title("Money Received")
                    .message(String.format("You received ₹%s from %s. Ref: %s",
                            amount.toPlainString(), sender.getFullName(), referenceId))
                    .build();
            notificationRepository.save(notification);
        } catch (Exception e) {
            log.error("Failed to create credit notification for user {}", user.getId(), e);
        }
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> getNotifications(Pageable pageable) {
        Long userId = securityUtils.getCurrentUserId();
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                .map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public long getUnreadCount() {
        Long userId = securityUtils.getCurrentUserId();
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markAsRead(Long notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found: " + notificationId));
        notification.setRead(true);
        notification = notificationRepository.save(notification);
        return mapToResponse(notification);
    }

    @Transactional
    public void markAllAsRead() {
        Long userId = securityUtils.getCurrentUserId();
        notificationRepository.markAllAsRead(userId);
    }

    private NotificationResponse mapToResponse(Notification notification) {
        return NotificationResponse.builder()
                .id(notification.getId())
                .type(notification.getType().name())
                .title(notification.getTitle())
                .message(notification.getMessage())
                .read(notification.isRead())
                .createdAt(notification.getCreatedAt())
                .build();
    }
}
