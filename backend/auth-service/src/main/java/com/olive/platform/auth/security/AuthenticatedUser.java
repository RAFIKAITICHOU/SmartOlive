package com.olive.platform.auth.security;

import com.olive.platform.auth.entity.Role;

import java.util.UUID;

public record AuthenticatedUser(
        UUID userId,
        String email,
        Role role
) {
}
