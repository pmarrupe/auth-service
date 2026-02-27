package com.example.authservice;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class AuthController {

    private final UserService service;

    public AuthController(UserService service) {
        this.service = service;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@RequestParam("username") String username,
                                      @RequestParam("password") String password) {
        return ResponseEntity.ok(service.register(username, password));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestParam("username") String username,
                                   @RequestParam("password") String password) {
        try {
            boolean success = service.login(username, password);
            return success
                    ? ResponseEntity.ok("Login successful")
                    : ResponseEntity.status(401).body("Invalid credentials");
        } catch (AccountLockedException ex) {
            return ResponseEntity.status(423).body("Account locked until " + ex.getLockedUntil());
        }
    }

    @DeleteMapping("/{username}")
    public ResponseEntity<?> delete(@PathVariable("username") String username) {
        service.delete(username);
        return ResponseEntity.ok("User deleted");
    }

    @PostMapping("/password-reset/request")
    public ResponseEntity<?> requestPasswordReset(@RequestParam("username") String username) {
        String token = service.requestPasswordReset(username);
        java.util.Map<String, Object> response = new java.util.HashMap<>();
        response.put("message", "If the user exists, a reset token was issued.");
        if (token != null) {
            response.put("token", token);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/password-reset/confirm")
    public ResponseEntity<?> confirmPasswordReset(@RequestParam("token") String token,
                                                  @RequestParam("newPassword") String newPassword) {
        boolean success = service.confirmPasswordReset(token, newPassword);
        return success
                ? ResponseEntity.ok("Password reset successful")
                : ResponseEntity.badRequest().body("Invalid or expired token");
    }

    @PostMapping("/password/change")
    public ResponseEntity<?> changePassword(@RequestParam("username") String username,
                                            @RequestParam("currentPassword") String currentPassword,
                                            @RequestParam("newPassword") String newPassword) {
        boolean success = service.changePassword(username, currentPassword, newPassword);
        return success
                ? ResponseEntity.ok("Password changed")
                : ResponseEntity.status(401).body("Invalid credentials");
    }
}
