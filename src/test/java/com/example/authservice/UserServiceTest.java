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

    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(repository);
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
}
