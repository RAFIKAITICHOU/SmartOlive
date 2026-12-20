package com.olive.platform.auth.service;

import com.olive.platform.auth.dto.AuthResponse;
import com.olive.platform.auth.dto.LoginRequest;
import com.olive.platform.auth.dto.RefreshTokenRequest;
import com.olive.platform.auth.dto.RegisterRequest;
import com.olive.platform.auth.entity.RefreshToken;
import com.olive.platform.auth.entity.Role;
import com.olive.platform.auth.entity.User;
import com.olive.platform.auth.exception.AccountDisabledException;
import com.olive.platform.auth.exception.EmailAlreadyExistsException;
import com.olive.platform.auth.exception.InvalidCredentialsException;
import com.olive.platform.auth.exception.InvalidTokenException;
import com.olive.platform.auth.mapper.UserMapper;
import com.olive.platform.auth.repository.RefreshTokenRepository;
import com.olive.platform.auth.repository.UserRepository;
import com.olive.platform.auth.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                jwtService,
                new UserMapper()
        );
    }

    @Test
    void shouldRegisterFarmerWithRoleFarmerAndReturnTokens() {
        RegisterRequest request = new RegisterRequest("Youssef Alami", "youssef@olive.ma", "StrongPass123!");
        when(userRepository.existsByEmailIgnoreCase("youssef@olive.ma")).thenReturn(false);
        when(passwordEncoder.encode("StrongPass123!")).thenReturn("bcrypt_hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateAccessToken(any(User.class))).thenReturn("access-jwt");
        when(jwtService.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);

        AuthResponse response = authService.registerFarmer(request);

        assertThat(response.accessToken()).isEqualTo("access-jwt");
        assertThat(response.refreshToken()).isNotBlank();
        assertThat(response.user().role()).isEqualTo(Role.ROLE_FARMER);
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void shouldRejectDuplicateRegistrationEmail() {
        RegisterRequest request = new RegisterRequest("Youssef", "dup@olive.ma", "StrongPass123!");
        when(userRepository.existsByEmailIgnoreCase("dup@olive.ma")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerFarmer(request))
                .isInstanceOf(EmailAlreadyExistsException.class);
    }

    @Test
    void shouldRejectLoginWithWrongPassword() {
        User user = new User("Youssef", "youssef@olive.ma", "bcrypt_hash", Role.ROLE_FARMER, true);
        when(userRepository.findByEmailIgnoreCase("youssef@olive.ma")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass", "bcrypt_hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("youssef@olive.ma", "WrongPass")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void shouldRejectLoginForDisabledAccount() {
        User disabledUser = new User("Disabled", "disabled@olive.ma", "bcrypt_hash", Role.ROLE_FARMER, false);
        when(userRepository.findByEmailIgnoreCase("disabled@olive.ma")).thenReturn(Optional.of(disabledUser));
        when(passwordEncoder.matches("ValidPass", "bcrypt_hash")).thenReturn(true);

        assertThatThrownBy(() -> authService.login(new LoginRequest("disabled@olive.ma", "ValidPass")))
                .isInstanceOf(AccountDisabledException.class);
    }

    @Test
    void shouldRotateRefreshTokenOnValidRefresh() {
        User user = new User("Nadia", "nadia@olive.ma", "hash", Role.ROLE_AGRONOMIST, true);
        RefreshToken existing = new RefreshToken("old-refresh", user, Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByToken("old-refresh")).thenReturn(Optional.of(existing));
        when(jwtService.generateAccessToken(user)).thenReturn("new-access-jwt");
        when(jwtService.getRefreshExpirationMs()).thenReturn(604_800_000L);
        when(jwtService.getAccessExpirationSeconds()).thenReturn(900L);

        AuthResponse response = authService.refresh(new RefreshTokenRequest("old-refresh"));

        assertThat(existing.isRevoked()).isTrue();
        assertThat(response.accessToken()).isEqualTo("new-access-jwt");
        assertThat(response.refreshToken()).isNotEqualTo("old-refresh");
    }

    @Test
    void shouldRejectRevokedRefreshToken() {
        User user = new User("Nadia", "nadia@olive.ma", "hash", Role.ROLE_AGRONOMIST, true);
        RefreshToken revoked = new RefreshToken("revoked-token", user, Instant.now().plusSeconds(3600));
        revoked.setRevoked(true);
        when(refreshTokenRepository.findByToken("revoked-token")).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> authService.refresh(new RefreshTokenRequest("revoked-token")))
                .isInstanceOf(InvalidTokenException.class);
    }
}
