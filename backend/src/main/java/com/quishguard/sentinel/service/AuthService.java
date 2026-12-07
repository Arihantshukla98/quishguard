package com.quishguard.sentinel.service;

import com.quishguard.sentinel.entity.UserEntity;
import com.quishguard.sentinel.exception.ScanNotFoundException;
import com.quishguard.sentinel.repository.UserRepository;
import com.quishguard.sentinel.util.HashUtil;
import com.quishguard.sentinel.util.JwtUtil;
import com.quishguard.sentinel.dto.AuthRequestDto;
import com.quishguard.sentinel.dto.AuthResponseDto;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * Authentication service — register, login, refresh, logout using JJWT 0.12.x.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public AuthResponseDto register(AuthRequestDto request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalArgumentException("EMAIL_ALREADY_EXISTS");
        }

        UserEntity user = UserEntity.builder()
            .email(request.email())
            .passwordHash(passwordEncoder.encode(request.password()))
            .role("USER")
            .createdAt(LocalDateTime.now())
            .build();
        user = userRepository.save(user);

        return generateTokens(user);
    }

    public AuthResponseDto login(AuthRequestDto request) {
        UserEntity user = userRepository.findByEmail(request.email())
            .orElseThrow(() -> new IllegalArgumentException("INVALID_CREDENTIALS"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new IllegalArgumentException("INVALID_CREDENTIALS");
        }

        return generateTokens(user);
    }

    public AuthResponseDto refresh(String refreshToken) {
        if (!jwtUtil.validateToken(refreshToken) || !jwtUtil.isRefreshToken(refreshToken)) {
            throw new IllegalArgumentException("INVALID_REFRESH_TOKEN");
        }

        String userId = jwtUtil.extractUserId(refreshToken);
        UserEntity user = userRepository.findById(java.util.UUID.fromString(userId))
            .orElseThrow(() -> new ScanNotFoundException("USER_NOT_FOUND"));

        // Verify refresh token hash matches stored hash
        String tokenHash = HashUtil.hashRefreshToken(refreshToken);
        if (!tokenHash.equals(user.getRefreshTokenHash())) {
            throw new IllegalArgumentException("REFRESH_TOKEN_REVOKED");
        }

        return generateTokens(user);
    }

    public void logout(String userId) {
        userRepository.findById(java.util.UUID.fromString(userId)).ifPresent(user -> {
            user.setRefreshTokenHash(null);
            userRepository.save(user);
        });
    }

    private AuthResponseDto generateTokens(UserEntity user) {
        String accessToken = jwtUtil.generateAccessToken(
            user.getId().toString(), user.getEmail(), user.getRole());
        String refreshToken = jwtUtil.generateRefreshToken(user.getId().toString());

        // Store refresh token hash
        user.setRefreshTokenHash(HashUtil.hashRefreshToken(refreshToken));
        userRepository.save(user);

        return new AuthResponseDto(
            accessToken, refreshToken,
            user.getId().toString(), user.getEmail(), user.getRole()
        );
    }
}
