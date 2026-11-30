package com.finance.core.service;

import com.finance.core.model.User;
import com.finance.core.repository.UserRepository;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.regex.Pattern;

public class AuthService {
    private static final Pattern LOGIN_PATTERN = Pattern.compile("[a-z0-9_.-]{3,30}");
    private final UserRepository userRepository;

    public AuthService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void register(String login, String password) {
        String normalizedLogin = normalizeAndValidateLogin(login);
        validatePassword(password);
        if (userRepository.findByLogin(normalizedLogin).isPresent()) {
            throw new IllegalArgumentException("Пользователь с таким логином уже существует.");
        }
        userRepository.save(new User(normalizedLogin, PasswordHasher.hashToString(password)));
    }

    public User authenticate(String login, String password) {
        String normalizedLogin = login == null ? "" : login.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByLogin(normalizedLogin)
                .orElseThrow(() -> new IllegalArgumentException("Неверный логин или пароль."));
        byte[] expected = user.getPasswordHash().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] actual = PasswordHasher.hashToString(password == null ? "" : password)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, actual)) {
            throw new IllegalArgumentException("Неверный логин или пароль.");
        }
        return user;
    }

    private String normalizeAndValidateLogin(String login) {
        String normalized = login == null ? "" : login.trim().toLowerCase(Locale.ROOT);
        if (!LOGIN_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Логин: 3–30 символов, только латинские буквы, цифры, точка, дефис и подчёркивание.");
        }
        return normalized;
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 4 || password.length() > 72) {
            throw new IllegalArgumentException("Пароль должен содержать от 4 до 72 символов.");
        }
    }
}
