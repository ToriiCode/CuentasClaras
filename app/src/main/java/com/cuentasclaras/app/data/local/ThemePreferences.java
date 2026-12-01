package com.cuentasclaras.app.data.local;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Gestiona las preferencias de tema claro/oscuro y el modo automático controlado por
 * el sensor de luminosidad usando SharedPreferences.
 */
public class ThemePreferences {

    private static final String PREFS_NAME = "cuentas_claras_theme_prefs";
    private static final String KEY_AUTO_LIGHT_SENSOR = "auto_light_sensor_enabled";
    private static final String KEY_DARK_MODE_MANUAL = "dark_mode_manual";

    private final SharedPreferences prefs;

    public ThemePreferences(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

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

    /**
     * Aplica el tema guardado al iniciar la app si el modo automático por sensor no está activo.
     */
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
}
