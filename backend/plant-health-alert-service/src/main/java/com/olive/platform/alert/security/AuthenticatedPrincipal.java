package com.olive.platform.alert.security;

import java.util.UUID;

public record AuthenticatedPrincipal(
        UUID userId,
        String email,
        String role
) {
}
