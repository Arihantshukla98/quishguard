package com.quishguard.sentinel.dto;

/**
 * Authentication response — Java Record with access + refresh tokens.
 */
public record AuthResponseDto(
        String accessToken,
        String refreshToken,
        String userId,
        String email,
        String role
) {}
