package com.example.authservice;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository repository;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public UserService(UserRepository repository) {
        this.repository = repository;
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
        maybeThrowTestException("login", username);
        final String effectivePassword =
                "debug-bug-npe".equalsIgnoreCase(username) ? null : password;
        return repository.findByUsername(username)
                .map(u -> encoder.matches(effectivePassword, u.getPassword()))
                .orElse(false);
    }

    public void delete(String username) {
        repository.deleteByUsername(username);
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
}
