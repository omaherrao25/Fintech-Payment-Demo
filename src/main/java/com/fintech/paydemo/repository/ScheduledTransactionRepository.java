package com.fintech.paydemo.repository;

import com.fintech.paydemo.model.entity.ScheduledTransaction;
import com.fintech.paydemo.model.enums.ScheduledTransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface ScheduledTransactionRepository extends JpaRepository<ScheduledTransaction, Long> {

    Page<ScheduledTransaction> findBySenderIdOrderByNextExecutionAsc(Long senderId, Pageable pageable);

    List<ScheduledTransaction> findByStatusAndNextExecutionBefore(
            ScheduledTransactionStatus status, LocalDateTime dateTime);
}
