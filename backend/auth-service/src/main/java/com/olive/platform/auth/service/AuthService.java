package com.olive.platform.auth.service;

import com.olive.platform.auth.dto.AuthResponse;
import com.olive.platform.auth.dto.LoginRequest;
import com.olive.platform.auth.dto.RefreshTokenRequest;
import com.olive.platform.auth.dto.RegisterRequest;
import com.olive.platform.auth.dto.UserResponse;
import com.olive.platform.auth.entity.RefreshToken;
import com.olive.platform.auth.entity.Role;
import com.olive.platform.auth.entity.User;
import com.olive.platform.auth.exception.AccountDisabledException;
import com.olive.platform.auth.exception.EmailAlreadyExistsException;
import com.olive.platform.auth.exception.InvalidCredentialsException;
import com.olive.platform.auth.exception.InvalidTokenException;
import com.olive.platform.auth.exception.ResourceNotFoundException;
import com.olive.platform.auth.exception.TooManyRequestsException;
import com.olive.platform.auth.mapper.UserMapper;
import com.olive.platform.auth.repository.RefreshTokenRepository;
import com.olive.platform.auth.repository.UserRepository;
import com.olive.platform.auth.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Service
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final LoginAttemptService loginAttemptService;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserMapper userMapper
    ) {
        this(userRepository, refreshTokenRepository, passwordEncoder, jwtService, userMapper,
                new LoginAttemptService(5, 900));
    }

    @Autowired
    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            UserMapper userMapper,
            LoginAttemptService loginAttemptService
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.loginAttemptService = loginAttemptService;
    }

    @Transactional
    public AuthResponse registerFarmer(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }

        // EF01: Self-registration is restricted to farmers; agronomists are provisioned by admins
        User user = new User(
                request.fullName().trim(),
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                Role.ROLE_FARMER,
                true
        );
        User savedUser = userRepository.save(user);
        return issueTokenPair(savedUser);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (loginAttemptService.isBlocked(normalizedEmail)) {
            throw new TooManyRequestsException("Too many failed login attempts. Account temporarily locked.");
        }

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElse(null);

        if (user == null || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            loginAttemptService.recordFailure(normalizedEmail);
            throw new InvalidCredentialsException();
        }
        if (!user.isEnabled()) {
            throw new AccountDisabledException();
        }

        loginAttemptService.recordSuccess(normalizedEmail);
        return issueTokenPair(user);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        RefreshToken existing = refreshTokenRepository.findByToken(request.refreshToken().trim())
                .orElseThrow(() -> new InvalidTokenException("Refresh token not found"));

        if (existing.isRevoked() || existing.isExpired(Instant.now())) {
            throw new InvalidTokenException("Refresh token is expired or revoked");
        }

        User user = existing.getUser();
        if (!user.isEnabled()) {
            throw new AccountDisabledException();
        }

        // Rotate refresh token on every use
        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        return issueTokenPair(user);
    }

    @Transactional
    public void logout(UUID userId) {
        refreshTokenRepository.revokeAllActiveByUserId(userId);
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return userMapper.toResponse(user);
    }

    private AuthResponse issueTokenPair(User user) {
        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = generateOpaqueRefreshToken();
        Instant refreshExpiry = Instant.now().plusMillis(jwtService.getRefreshExpirationMs());

        RefreshToken refreshToken = new RefreshToken(rawRefreshToken, user, refreshExpiry);
        refreshTokenRepository.save(refreshToken);

        return new AuthResponse(
                accessToken,
                rawRefreshToken,
                "Bearer",
                jwtService.getAccessExpirationSeconds(),
                userMapper.toResponse(user)
        );
    }

    private String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[48];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
