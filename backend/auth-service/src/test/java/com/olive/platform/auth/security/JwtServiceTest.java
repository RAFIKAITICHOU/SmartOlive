package com.olive.platform.auth.security;

import com.olive.platform.auth.entity.Role;
import com.olive.platform.auth.entity.User;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET =
            "b2xpdmUtZGlzZWFzZS1wbGF0Zm9ybS1zdXBlci1zZWN1cmUtand0LXNlY3JldC1rZXktMjAyNi1vbHYy";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(TEST_SECRET, 900_000L, 604_800_000L);
    }

    @Test
    void shouldGenerateAndParseValidAccessToken() {
        User user = new User("Karim Benali", "karim@olive.ma", "hashed", Role.ROLE_FARMER, true);

        String token = jwtService.generateAccessToken(user);
        AuthenticatedUser parsed = jwtService.parseAccessToken(token);

        assertThat(parsed.userId()).isEqualTo(user.getId());
        assertThat(parsed.email()).isEqualTo("karim@olive.ma");
        assertThat(parsed.role()).isEqualTo(Role.ROLE_FARMER);
    }

    @Test
    void shouldRejectTamperedToken() {
        User user = new User("Karim Benali", "karim@olive.ma", "hashed", Role.ROLE_FARMER, true);
        String token = jwtService.generateAccessToken(user) + "tampered";

        assertThatThrownBy(() -> jwtService.parseAccessToken(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void shouldRejectExpiredToken() {
        JwtService expiredJwtService = new JwtService(TEST_SECRET, -1000L, 604_800_000L);
        User user = new User("Karim Benali", "karim@olive.ma", "hashed", Role.ROLE_AGRONOMIST, true);

        String expiredToken = expiredJwtService.generateAccessToken(user);

        assertThatThrownBy(() -> jwtService.parseAccessToken(expiredToken))
                .isInstanceOf(JwtException.class);
    }
}
