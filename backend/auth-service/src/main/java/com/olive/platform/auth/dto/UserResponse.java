package com.olive.platform.auth.dto;

import com.olive.platform.auth.entity.Role;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String fullName,
        String email,
        Role role,
        boolean enabled,
        Instant createdAt
) {
}
