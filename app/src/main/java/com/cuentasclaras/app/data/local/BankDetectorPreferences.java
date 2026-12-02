package com.cuentasclaras.app.data.local;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.cuentasclaras.app.data.service.BankNotificationListenerService;

/**
 * Preferencias locales para el detector automático de notificaciones bancarias (solo lectura).
 * También verifica si el usuario concedió el permiso oficial de Acceso a Notificaciones de Android.
 */
public class BankDetectorPreferences {

    private static final String PREFS_NAME = "cuentas_claras_bank_detector";
    private static final String KEY_ENABLED = "bank_detector_enabled";
    private static final String KEY_LAST_DETECTED = "bank_last_detected_summary";
    private static final String KEY_LAST_HASH = "bank_last_notification_hash";
    private static final String KEY_LAST_TIME = "bank_last_notification_time";

    private final SharedPreferences prefs;

    public BankDetectorPreferences(@NonNull Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isDetectorEnabled() {
        return prefs.getBoolean(KEY_ENABLED, false);
    }

    public void setDetectorEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    @Nullable
    public String getLastDetectedSummary() {
        return prefs.getString(KEY_LAST_DETECTED, null);
    }

    public void setLastDetectedSummary(@NonNull String summary) {
        prefs.edit().putString(KEY_LAST_DETECTED, summary).apply();
    }

    /**
     * Evita duplicar la misma notificación si el sistema operativo la reemite en menos de 15 segundos.
     */
    public boolean isDuplicateRecent(String hash) {
        String prevHash = prefs.getString(KEY_LAST_HASH, "");
        long prevTime = prefs.getLong(KEY_LAST_TIME, 0L);
        long now = System.currentTimeMillis();
        if (hash.equals(prevHash) && (now - prevTime) < 15_000L) {
            return true;
        }
        prefs.edit()
                .putString(KEY_LAST_HASH, hash)
                .putLong(KEY_LAST_TIME, now)
                .apply();
        return false;
    }

    /**
     * Comprueba si el usuario otorgó permiso de lectura de notificaciones en los Ajustes de Android.
     */
    public static boolean isNotificationAccessGranted(@NonNull Context context) {
        try {
            String enabledListeners = Settings.Secure.getString(
                    context.getContentResolver(), "enabled_notification_listeners");
            if (TextUtils.isEmpty(enabledListeners)) {
                return false;
            }
            ComponentName expected = new ComponentName(context, BankNotificationListenerService.class);
            String expectedFlat = expected.flattenToString();
            String expectedShort = expected.flattenToShortString();
            for (String item : enabledListeners.split(":")) {
                if (expectedFlat.equalsIgnoreCase(item) || expectedShort.equalsIgnoreCase(item)) {
                    return true;
                }
            }
        } catch (Exception ignored) {
            return false;
        }
        return false;
    }
}
