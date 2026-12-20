package com.olive.platform.diagnosis.security;

import java.util.UUID;

public record AuthenticatedPrincipal(
        UUID userId,
        String email,
        String role
) {
}
