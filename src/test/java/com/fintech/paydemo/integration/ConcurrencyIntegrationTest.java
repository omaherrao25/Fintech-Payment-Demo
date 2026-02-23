package com.fintech.paydemo.integration;

import com.fintech.paydemo.model.entity.User;
import com.fintech.paydemo.model.entity.Wallet;
import com.fintech.paydemo.model.enums.Role;
import com.fintech.paydemo.repository.UserRepository;
import com.fintech.paydemo.repository.WalletRepository;
import com.fintech.paydemo.dto.request.SendMoneyRequest;
import com.fintech.paydemo.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@AutoConfigureMockMvc
class ConcurrencyIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private WalletRepository walletRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    private User userA;
    private User userB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        // Create two users with wallets for concurrency testing
        userA = userRepository.save(User.builder()
                .email("concurrent_a_" + System.nanoTime() + "@test.com")
                .password(passwordEncoder.encode("password"))
                .fullName("User A")
                .role(Role.USER)
                .dailyTransferLimit(new BigDecimal("999999"))
                .build());

        userB = userRepository.save(User.builder()
                .email("concurrent_b_" + System.nanoTime() + "@test.com")
                .password(passwordEncoder.encode("password"))
                .fullName("User B")
                .role(Role.USER)
                .dailyTransferLimit(new BigDecimal("999999"))
                .build());

        walletRepository.save(Wallet.builder().user(userA).balance(new BigDecimal("10000")).build());
        walletRepository.save(Wallet.builder().user(userB).balance(new BigDecimal("10000")).build());

        tokenA = jwtTokenProvider.generateAccessToken(userA.getEmail());
        tokenB = jwtTokenProvider.generateAccessToken(userB.getEmail());
    }

    @Test
    void concurrentTransfers_shouldMaintainCorrectBalances() throws Exception {
        int threadCount = 10;
        BigDecimal transferAmount = new BigDecimal("100");
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        List<Future<Integer>> futures = new ArrayList<>();

        // 5 transfers A->B and 5 transfers B->A concurrently
        for (int i = 0; i < threadCount; i++) {
            final boolean aToB = i % 2 == 0;
            futures.add(executor.submit(() -> {
                latch.countDown();
                latch.await();

                String token = aToB ? tokenA : tokenB;
                String receiverEmail = aToB ? userB.getEmail() : userA.getEmail();

                SendMoneyRequest request = SendMoneyRequest.builder()
                        .receiverEmail(receiverEmail)
                        .amount(transferAmount)
                        .description("Concurrent test")
                        .build();

                return mockMvc.perform(post("/api/transfer/send")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            }));
        }

        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);

        // Verify total money is conserved (should still be 20000 total)
        Wallet walletA = walletRepository.findByUserId(userA.getId()).orElseThrow();
        Wallet walletB = walletRepository.findByUserId(userB.getId()).orElseThrow();

        BigDecimal totalBalance = walletA.getBalance().add(walletB.getBalance());
        assertThat(totalBalance).isEqualByComparingTo(new BigDecimal("20000"));
    }
}
