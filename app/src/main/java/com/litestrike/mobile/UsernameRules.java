package com.litestrike.mobile;
import java.util.Locale;
import java.util.regex.Pattern;
public final class UsernameRules {
    private static final Pattern VALID = Pattern.compile("[a-z0-9_]{3,20}");
    private UsernameRules() {}
    public static String normalize(String username) {
        if (username == null) throw new IllegalArgumentException("Введи имя пользователя.");
        String value = username.trim().toLowerCase(Locale.ROOT);
        if (!VALID.matcher(value).matches())
            throw new IllegalArgumentException("Имя: 3–20 символов, только латинские буквы, цифры и _.");
        return value;
    }
}
