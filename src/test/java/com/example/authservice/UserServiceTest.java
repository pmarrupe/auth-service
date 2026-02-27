package com.example.authservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository repository;

    @Mock
    private PasswordResetTokenRepository resetTokenRepository;

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(repository, resetTokenRepository);
    }

    @Test
    void registerSavesUserWithEncodedPassword() {
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        when(repository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = service.register("alice", "secret");

        verify(repository).save(captor.capture());
        User toSave = captor.getValue();
        assertEquals("alice", toSave.getUsername());
        assertNotNull(toSave.getPassword());
        assertNotEquals("secret", toSave.getPassword());
        assertEquals("alice", saved.getUsername());
    }

    @Test
    void loginReturnsTrueWhenPasswordMatches() {
        User stored = new User("bob", new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("pw"));
        when(repository.findByUsername("bob")).thenReturn(Optional.of(stored));

        assertTrue(service.login("bob", "pw"));
    }

    @Test
    void loginReturnsFalseWhenUserMissing() {
        when(repository.findByUsername("missing")).thenReturn(Optional.empty());

        assertFalse(service.login("missing", "pw"));
    }

    @Test
    void requestPasswordResetReturnsTokenForExistingUser() {
        User user = new User("alice", "hashed");
        when(repository.findByUsername("alice")).thenReturn(Optional.of(user));

        String token = service.requestPasswordReset("alice");

        assertNotNull(token);
        verify(resetTokenRepository).save(any(PasswordResetToken.class));
    }

    @Test
    void confirmPasswordResetUpdatesPassword() {
        User user = new User("alice", new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("old"));
        PasswordResetToken token = new PasswordResetToken(user, "hash", java.time.Instant.now().plusSeconds(60), java.time.Instant.now());
        when(resetTokenRepository.findFirstByTokenHashAndUsedAtIsNullAndExpiresAtAfter(anyString(), any()))
                .thenReturn(Optional.of(token));

        boolean success = service.confirmPasswordReset("rawtoken", "newpass");

        assertTrue(success);
        verify(repository).save(any(User.class));
        verify(resetTokenRepository).save(any(PasswordResetToken.class));
    }

    @Test
    void loginLocksAfterThreshold() {
        User user = new User("bob", new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("pw"));
        when(repository.findByUsername("bob")).thenReturn(Optional.of(user));
        service.setLockoutThreshold(1);
        service.setLockoutDuration(java.time.Duration.ofMinutes(1));

        boolean success = service.login("bob", "wrong");

        assertFalse(success);
        assertNotNull(user.getLockedUntil());
    }
}
