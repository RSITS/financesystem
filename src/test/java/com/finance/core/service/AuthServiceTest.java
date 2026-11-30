package com.finance.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.finance.testing.InMemoryUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthServiceTest {
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(new InMemoryUserRepository());
    }

    @Test
    void registersAndAuthenticatesUser() {
        authService.register("Alice", "secret");

        assertEquals("alice", authService.authenticate("ALICE", "secret").getLogin());
    }

    @Test
    void supportsSeveralUsers() {
        authService.register("alice", "first");
        authService.register("bob", "second");

        assertEquals("alice", authService.authenticate("alice", "first").getLogin());
        assertEquals("bob", authService.authenticate("bob", "second").getLogin());
    }

    @Test
    void rejectsWrongPassword() {
        authService.register("alice", "secret");

        assertThrows(IllegalArgumentException.class,
                () -> authService.authenticate("alice", "wrong"));
    }

    @Test
    void rejectsUnknownUser() {
        assertThrows(IllegalArgumentException.class,
                () -> authService.authenticate("nobody", "secret"));
    }

    @Test
    void rejectsDuplicateLoginIgnoringCase() {
        authService.register("alice", "secret");

        assertThrows(IllegalArgumentException.class,
                () -> authService.register("ALICE", "other"));
    }

    @Test
    void validatesLoginAndPassword() {
        assertThrows(IllegalArgumentException.class, () -> authService.register("a", "secret"));
        assertThrows(IllegalArgumentException.class, () -> authService.register("../alice", "secret"));
        assertThrows(IllegalArgumentException.class, () -> authService.register("alice", "123"));
    }
}
