package com.olive.platform.notification.security;

import java.util.UUID;

public record AuthenticatedPrincipal(
        UUID userId,
        String email,
        String role
) {
}
