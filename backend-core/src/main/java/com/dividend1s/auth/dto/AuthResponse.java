package com.dividend1s.auth.dto;

import java.util.UUID;

public record AuthResponse(
        UUID userId,
        String accessToken,
        long expiresIn
) {}
