package com.olive.platform.review.security;

import java.util.UUID;

public record AuthenticatedPrincipal(
        UUID userId,
        String email,
        String role
) {
}
