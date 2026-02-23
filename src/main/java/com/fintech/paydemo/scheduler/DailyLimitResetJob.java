package com.fintech.paydemo.scheduler;

import com.fintech.paydemo.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class DailyLimitResetJob {

    private final UserRepository userRepository;

    @Scheduled(cron = "0 0 0 * * *") // Midnight every day
    @Transactional
    public void resetDailyTransferred() {
        userRepository.resetAllDailyTransferred();
        log.info("Reset daily transferred amounts for all users");
    }
}
