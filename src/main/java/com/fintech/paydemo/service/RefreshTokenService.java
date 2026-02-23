package com.fintech.paydemo.service;

import com.fintech.paydemo.config.JwtConfig;
import com.fintech.paydemo.exception.InvalidTokenException;
import com.fintech.paydemo.model.entity.RefreshToken;
import com.fintech.paydemo.model.entity.User;
import com.fintech.paydemo.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtConfig jwtConfig;

    @Transactional
    public RefreshToken createRefreshToken(User user) {
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(UUID.randomUUID().toString())
                .expiresAt(LocalDateTime.now().plusSeconds(jwtConfig.getRefreshTokenExpirationMs() / 1000))
                .build();
        return refreshTokenRepository.save(refreshToken);
    }

    @Transactional
    public RefreshToken rotateRefreshToken(String token) {
        RefreshToken existingToken = refreshTokenRepository.findByToken(token)
                .orElseThrow(() -> new InvalidTokenException("Refresh token not found"));

        if (existingToken.isRevoked()) {
            // Possible token reuse attack - revoke all tokens for this user
            refreshTokenRepository.revokeAllByUserId(existingToken.getUser().getId());
            throw new InvalidTokenException("Refresh token has been revoked. All sessions invalidated.");
        }

        if (existingToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidTokenException("Refresh token has expired");
        }

        // Revoke old token
        existingToken.setRevoked(true);
        refreshTokenRepository.save(existingToken);

        // Create new token
        return createRefreshToken(existingToken.getUser());
    }

    @Transactional
    public void revokeAllUserTokens(Long userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
    }
}
