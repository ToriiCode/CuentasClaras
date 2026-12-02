package com.cuentasclaras.app.util;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;

import java.util.regex.Pattern;

/**
 * Validaciones de entrada (Java puro) + helper TextWatcher para validación en tiempo real.
 */
public final class InputValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern MONTH_PATTERN =
            Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    public static final double MAX_ALLOWED_AMOUNT = 999_999_999.0;

    public interface OnTextChanged {
        void onChanged(@NonNull String text);
    }

    private InputValidator() {
    }

    /** Crea un TextWatcher compacto para validar campos mientras el usuario escribe. */
    public static TextWatcher watch(@NonNull OnTextChanged callback) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                callback.onChanged(s != null ? s.toString() : "");
            }
        };
    }

    public static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    public static boolean isValidEmail(String email) {
        return isNotBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 6;
    }

    public static boolean passwordsMatch(String password, String confirmPassword) {
        return password != null && password.equals(confirmPassword);
    }

    public static double parsePositiveAmount(String rawAmount) {
        if (!isNotBlank(rawAmount)) return -1;
        try {
            double parsed = Double.parseDouble(rawAmount.trim().replace(",", "."));
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) return -1;
            return (parsed > 0.0 && parsed <= MAX_ALLOWED_AMOUNT) ? parsed : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    public static double parseNonNegativeAmount(String rawAmount) {
        if (!isNotBlank(rawAmount)) return 0.0;
        try {
            double parsed = Double.parseDouble(rawAmount.trim().replace(",", "."));
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) return -1;
            return (parsed >= 0.0 && parsed <= MAX_ALLOWED_AMOUNT) ? parsed : -1;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    public static boolean isValidMonthKey(String monthKey) {
        return isNotBlank(monthKey) && MONTH_PATTERN.matcher(monthKey.trim()).matches();
    }

    public static String normalizeForComparison(String value) {
        return value == null ? "" : value.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
