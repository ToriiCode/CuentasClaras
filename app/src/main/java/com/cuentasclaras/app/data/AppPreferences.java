package com.cuentasclaras.app.data;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

/**
 * Preferencias locales (SharedPreferences) para:
 * 1) Tema claro/oscuro y sensor de luminosidad automático.
 * 2) Detector automático de notificaciones bancarias (solo lectura).
 */
public class AppPreferences {

    private static final String PREFS_NAME = "cuentas_claras_prefs";
    private static final String KEY_AUTO_LIGHT_SENSOR = "auto_light_sensor_enabled";
    private static final String KEY_DARK_MODE_MANUAL = "dark_mode_manual";
    private static final String KEY_BANK_DETECTOR_ENABLED = "bank_detector_enabled";
    private static final String KEY_BANK_LAST_DETECTED = "bank_last_detected_summary";
    private static final String KEY_BANK_LAST_HASH = "bank_last_notification_hash";
    private static final String KEY_BANK_LAST_TIME = "bank_last_notification_time";

    private final SharedPreferences prefs;

    public AppPreferences(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    // ==================== TEMA Y SENSOR DE LUZ ====================

    public boolean isAutoLightSensorEnabled() {
        return prefs.getBoolean(KEY_AUTO_LIGHT_SENSOR, false);
    }

    public void setAutoLightSensorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_AUTO_LIGHT_SENSOR, enabled).apply();
    }

    public boolean isDarkModeManual() {
        return prefs.getBoolean(KEY_DARK_MODE_MANUAL, false);
    }

    public void setDarkModeManual(boolean darkMode) {
        prefs.edit().putBoolean(KEY_DARK_MODE_MANUAL, darkMode).apply();
    }

    public void applySavedManualThemeIfNeeded() {
        if (!isAutoLightSensorEnabled()) {
            int desiredMode = isDarkModeManual()
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO;
            if (AppCompatDelegate.getDefaultNightMode() != desiredMode) {
                AppCompatDelegate.setDefaultNightMode(desiredMode);
            }
        }
    }

    // ==================== DETECTOR DE NOTIFICACIONES BANCARIAS ====================

    public boolean isBankDetectorEnabled() {
        return prefs.getBoolean(KEY_BANK_DETECTOR_ENABLED, false);
    }

    public void setBankDetectorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BANK_DETECTOR_ENABLED, enabled).apply();
    }

    @Nullable
    public String getLastDetectedBankSummary() {
        return prefs.getString(KEY_BANK_LAST_DETECTED, null);
    }

    public void setLastDetectedBankSummary(@NonNull String summary) {
        prefs.edit().putString(KEY_BANK_LAST_DETECTED, summary).apply();
    }

    /** Evita registrar duplicados si Android reemite la misma notificación en < 15 segundos. */
    public boolean isDuplicateRecentNotification(String hash) {
        String prevHash = prefs.getString(KEY_BANK_LAST_HASH, "");
        long prevTime = prefs.getLong(KEY_BANK_LAST_TIME, 0L);
        long now = System.currentTimeMillis();
        if (hash.equals(prevHash) && (now - prevTime) < 15_000L) {
            return true;
        }
        prefs.edit()
                .putString(KEY_BANK_LAST_HASH, hash)
                .putLong(KEY_BANK_LAST_TIME, now)
                .apply();
        return false;
    }

    /** Comprueba si el usuario otorgó Acceso a Notificaciones en Ajustes de Android. */
    public static boolean isNotificationAccessGranted(@NonNull Context context) {
        try {
            String enabled = Settings.Secure.getString(
                    context.getContentResolver(), "enabled_notification_listeners");
            if (TextUtils.isEmpty(enabled)) return false;
            ComponentName expected = new ComponentName(context, BankNotificationListenerService.class);
            String flat = expected.flattenToString();
            String shortName = expected.flattenToShortString();
            for (String item : enabled.split(":")) {
                if (flat.equalsIgnoreCase(item) || shortName.equalsIgnoreCase(item)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
            return false;
        }
        return false;
    }
}
