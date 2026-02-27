package com.example.authservice;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

@Service
public class UserService {

    private final UserRepository repository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom secureRandom = new SecureRandom();

    private int lockoutThreshold = 5;
    private Duration lockoutDuration = Duration.ofMinutes(15);
    private Duration resetTokenDuration = Duration.ofMinutes(15);

    public UserService(UserRepository repository, PasswordResetTokenRepository resetTokenRepository) {
        this.repository = repository;
        this.resetTokenRepository = resetTokenRepository;
    }

    public User register(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username is required");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("password is required");
        }

        maybeThrowTestException("register", username);
        final String effectivePassword =
                "debug-bug-npe".equalsIgnoreCase(username) ? null : password;
        User user = new User(username, encoder.encode(effectivePassword));
        return repository.save(user);
    }

    public boolean login(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username is required");
        }
        if (password == null || password.isBlank()) {
            throw new IllegalArgumentException("password is required");
        }

        maybeThrowTestException("login", username);
        final String effectivePassword =
                "debug-bug-npe".equalsIgnoreCase(username) ? null : password;
        if (username == null || password == null) {
            return false;
        }
        Optional<User> userOpt = repository.findByUsername(username);
        if (userOpt.isEmpty()) {
            return false;
        }
        User user = userOpt.get();
        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw new AccountLockedException(user.getLockedUntil());
        }
        boolean matches = encoder.matches(effectivePassword, user.getPassword());
        if (matches) {
            user.setFailedLoginCount(0);
            user.setLockedUntil(null);
            user.setLastFailedLoginAt(null);
            repository.save(user);
            return true;
        }
        user.setFailedLoginCount(user.getFailedLoginCount() + 1);
        user.setLastFailedLoginAt(now);
        if (user.getFailedLoginCount() >= lockoutThreshold) {
            user.setLockedUntil(now.plus(lockoutDuration));
        }
        repository.save(user);
        return false;
    }

    public void delete(String username) {
        repository.deleteByUsername(username);
    }

    public String requestPasswordReset(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        Optional<User> userOpt = repository.findByUsername(username);
        if (userOpt.isEmpty()) {
            return null;
        }
        User user = userOpt.get();
        String token = generateToken();
        String tokenHash = hashToken(token);
        Instant now = Instant.now();
        PasswordResetToken resetToken = new PasswordResetToken(
                user,
                tokenHash,
                now.plus(resetTokenDuration),
                now
        );
        resetTokenRepository.save(resetToken);
        return token;
    }

    public boolean confirmPasswordReset(String token, String newPassword) {
        if (token == null || token.isBlank() || newPassword == null || newPassword.isBlank()) {
            return false;
        }
        String tokenHash = hashToken(token);
        Optional<PasswordResetToken> tokenOpt =
                resetTokenRepository.findFirstByTokenHashAndUsedAtIsNullAndExpiresAtAfter(
                        tokenHash,
                        Instant.now()
                );
        if (tokenOpt.isEmpty()) {
            return false;
        }
        PasswordResetToken resetToken = tokenOpt.get();
        User user = resetToken.getUser();
        user.setPassword(encoder.encode(newPassword));
        repository.save(user);
        resetToken.setUsedAt(Instant.now());
        resetTokenRepository.save(resetToken);
        return true;
    }

    public boolean changePassword(String username, String currentPassword, String newPassword) {
        if (username == null || currentPassword == null || newPassword == null || newPassword.isBlank()) {
            return false;
        }
        Optional<User> userOpt = repository.findByUsername(username);
        if (userOpt.isEmpty()) {
            return false;
        }
        User user = userOpt.get();
        if (!encoder.matches(currentPassword, user.getPassword())) {
            return false;
        }
        user.setPassword(encoder.encode(newPassword));
        repository.save(user);
        return true;
    }

    void setLockoutThreshold(int lockoutThreshold) {
        this.lockoutThreshold = lockoutThreshold;
    }

    void setLockoutDuration(Duration lockoutDuration) {
        this.lockoutDuration = lockoutDuration;
    }

    void setResetTokenDuration(Duration resetTokenDuration) {
        this.resetTokenDuration = resetTokenDuration;
    }

    private void maybeThrowTestException(String action, String username) {
        if (username == null) {
            return;
        }
        if ("debug-error-npe".equalsIgnoreCase(username)) {
            throw new NullPointerException("Test NPE for " + action);
        }
        if ("debug-error-illegal".equalsIgnoreCase(username)) {
            throw new IllegalStateException("Test illegal state for " + action);
        }
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hashed);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to hash token", e);
        }
    }
}
