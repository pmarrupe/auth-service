package com.example.authservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private UserService service;

    @Test
    void registerReturnsOk() throws Exception {
        when(service.register(anyString(), anyString())).thenReturn(new User("alice", "hashed"));

        mockMvc.perform(post("/api/users/register")
                        .param("username", "alice")
                        .param("password", "secret")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isOk());
    }

    @Test
    void loginReturnsOkWhenValid() throws Exception {
        when(service.login("alice", "secret")).thenReturn(true);

        mockMvc.perform(post("/api/users/login")
                        .param("username", "alice")
                        .param("password", "secret")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isOk())
                .andExpect(content().string("Login successful"));
    }

    @Test
    void loginReturnsUnauthorizedWhenInvalid() throws Exception {
        when(service.login("alice", "bad")).thenReturn(false);

        mockMvc.perform(post("/api/users/login")
                        .param("username", "alice")
                        .param("password", "bad")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Invalid credentials"));
    }

    @Test
    void deleteReturnsOk() throws Exception {
        doNothing().when(service).delete("alice");

        mockMvc.perform(delete("/api/users/alice"))
                .andExpect(status().isOk())
                .andExpect(content().string("User deleted"));
    }

    @Test
    void loginReturnsLockedWhenAccountLocked() throws Exception {
        doThrow(new AccountLockedException(java.time.Instant.parse("2026-01-01T00:00:00Z")))
                .when(service).login("alice", "secret");

        mockMvc.perform(post("/api/users/login")
                        .param("username", "alice")
                        .param("password", "secret")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isLocked());
    }

    @Test
    void passwordResetRequestReturnsOk() throws Exception {
        when(service.requestPasswordReset("alice")).thenReturn("token");

        mockMvc.perform(post("/api/users/password-reset/request")
                        .param("username", "alice")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isOk());
    }

    @Test
    void passwordResetConfirmReturnsBadRequestOnInvalidToken() throws Exception {
        when(service.confirmPasswordReset("bad", "newpass")).thenReturn(false);

        mockMvc.perform(post("/api/users/password-reset/confirm")
                        .param("token", "bad")
                        .param("newPassword", "newpass")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changePasswordReturnsOkWhenValid() throws Exception {
        when(service.changePassword("alice", "old", "new")).thenReturn(true);

        mockMvc.perform(post("/api/users/password/change")
                        .param("username", "alice")
                        .param("currentPassword", "old")
                        .param("newPassword", "new")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isOk());
    }
}
