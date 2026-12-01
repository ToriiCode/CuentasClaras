package com.cuentasclaras.app.util;

import java.util.regex.Pattern;

/**
 * Clase de utilidades para validar entradas de usuario antes de operar en Firebase o SQLite.
 * Implementada en Java puro (sin dependencias de Android framework) para facilitar pruebas unitarias.
 */
public final class InputValidator {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern MONTH_PATTERN =
            Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    public static final double MAX_ALLOWED_AMOUNT = 999_999_999.0;

    private InputValidator() {
        // Clase utilitaria no instanciable
    }

    /**
     * Verifica que un texto no sea nulo ni esté vacío al recortar espacios.
     */
    public static boolean isNotBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /**
     * Valida el formato estándar de un correo electrónico.
     */
    public static boolean isValidEmail(String email) {
        return isNotBlank(email) && EMAIL_PATTERN.matcher(email.trim()).matches();
    }

    /**
     * Valida contraseña con mínimo 6 caracteres (requerimiento de Firebase Auth).
     */
    public static boolean isValidPassword(String password) {
        return password != null && password.length() >= 6;
    }

    /**
     * Valida que dos contraseñas coincidan exactamente.
     */
    public static boolean passwordsMatch(String password, String confirmPassword) {
        return password != null && password.equals(confirmPassword);
    }

    /**
     * Parsea y valida un monto numérico estrictamente positivo (> 0) dentro de un rango seguro.
     *
     * @param rawAmount texto ingresado por el usuario (acepta coma o punto decimal)
     * @return el valor numérico válido o -1 si es inválido
     */
    public static double parsePositiveAmount(String rawAmount) {
        if (!isNotBlank(rawAmount)) {
            return -1;
        }
        try {
            String normalized = rawAmount.trim().replace(",", ".");
            double parsed = Double.parseDouble(normalized);
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                return -1;
            }
            if (parsed <= 0.0 || parsed > MAX_ALLOWED_AMOUNT) {
                return -1;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /**
     * Parsea un monto no negativo (>= 0), útil para ahorro acumulado en metas.
     */
    public static double parseNonNegativeAmount(String rawAmount) {
        if (!isNotBlank(rawAmount)) {
            return 0.0;
        }
        try {
            String normalized = rawAmount.trim().replace(",", ".");
            double parsed = Double.parseDouble(normalized);
            if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
                return -1;
            }
            if (parsed < 0.0 || parsed > MAX_ALLOWED_AMOUNT) {
                return -1;
            }
            return parsed;
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    /**
     * Verifica el formato de mes YYYY-MM (por ejemplo, "2026-12").
     */
    public static boolean isValidMonthKey(String monthKey) {
        return isNotBlank(monthKey) && MONTH_PATTERN.matcher(monthKey.trim()).matches();
    }

    /**
     * Normaliza un texto para comparaciones insensibles a mayúsculas y espacios (detección de duplicados).
     */
    public static String normalizeForComparison(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
