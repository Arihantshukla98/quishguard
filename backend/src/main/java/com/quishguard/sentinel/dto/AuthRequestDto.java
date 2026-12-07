package com.quishguard.sentinel.dto;

/**
 * Authentication request — Java Record (NOT a class with getters).
 */
public record AuthRequestDto(
        String email,
        String password
) {}
