package com.dukaclose.api.auth;

import com.dukaclose.api.common.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class PasswordPolicy {

    private static final Set<String> COMMON = Set.of("password", "password1", "password123", "12345678", "123456789",
            "1234567890", "11111111", "00000000", "qwertyui", "qwerty123", "abcd1234", "admin123", "letmein1",
            "iloveyou", "welcome1", "duka1234", "dukaclose", "kenya123", "nairobi1");

    /** Throws 400 WEAK_PASSWORD with a message the person can act on. */
    public void check(String password, String displayName, String phone) {
        if (password == null || password.length() < 8) {
            throw weak("Use at least 8 characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw weak("That password is too long. Use at most 72 characters.");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(lower)) {
            throw weak("That password is too easy to guess. Choose another.");
        }
        if (password.chars().distinct().count() < 4) {
            throw weak("Use a mix of different characters, not the same few repeated.");
        }
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        String national = digits.length() >= 9 ? digits.substring(digits.length() - 9) : digits;
        if (national.length() == 9 && password.replaceAll("\\D", "").contains(national)) {
            throw weak("Do not use a phone number in your password.");
        }
        if (displayName != null && lower.equals(displayName.trim().toLowerCase(Locale.ROOT))) {
            throw weak("Do not use your own name as your password.");
        }
    }

    private static ApiException weak(String message) {
        return ApiException.badRequest("WEAK_PASSWORD", message);
    }
}