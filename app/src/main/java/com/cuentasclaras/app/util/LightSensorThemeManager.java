package com.cuentasclaras.app.util;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;

import com.cuentasclaras.app.data.local.ThemePreferences;

/**
 * Controlador del sensor de luminosidad (Sensor.TYPE_LIGHT) para alternar automáticamente
 * entre tema claro y oscuro usando umbral con histéresis y debounce temporal para evitar parpadeos.
 */
public class LightSensorThemeManager implements SensorEventListener {

    // Umbral inferior: por debajo de 20 lux activa modo oscuro
    public static final float DARK_THRESHOLD_LUX = 20.0f;
    // Umbral superior: por encima de 45 lux vuelve a modo claro (banda de histéresis de 25 lux)
    public static final float LIGHT_THRESHOLD_LUX = 45.0f;
    // Intervalo mínimo entre cambios de tema para ignorar sombras momentáneas
    private static final long MIN_SWITCH_INTERVAL_MS = 1500L;

    public interface OnLuxReadingListener {
        void onLuxChanged(float lux);
    }

    private final SensorManager sensorManager;
    @Nullable
    private final Sensor lightSensor;
    private final ThemePreferences themePreferences;
    @Nullable
    private OnLuxReadingListener luxListener;

    private boolean isRegistered = false;
    private long lastSwitchElapsedMs = 0L;

    public LightSensorThemeManager(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        this.sensorManager = (SensorManager) appContext.getSystemService(Context.SENSOR_SERVICE);
        this.lightSensor = (sensorManager != null)
                ? sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
                : null;
        this.themePreferences = new ThemePreferences(appContext);
    }

    /**
     * Indica si el dispositivo dispone físicamente de un sensor de luminosidad.
     */
    public boolean hasLightSensor() {
        return lightSensor != null;
    }

    public void setOnLuxReadingListener(@Nullable OnLuxReadingListener listener) {
        this.luxListener = listener;
    }

    /**
     * Registra el listener del sensor (debe llamarse en onResume).
     * Si no hay sensor o el modo automático está desactivado, no registra nada.
     */
    public void start() {
        if (!hasLightSensor() || !themePreferences.isAutoLightSensorEnabled() || isRegistered) {
            return;
        }
        try {
            isRegistered = sensorManager.registerListener(
                    this, lightSensor, SensorManager.SENSOR_DELAY_NORMAL);
        } catch (Exception ignored) {
            isRegistered = false;
        }
    }

    /**
     * Libera el listener del sensor (debe llamarse en onPause) para ahorrar batería y evitar fugas.
     */
    public void stop() {
        if (sensorManager != null && isRegistered) {
            try {
                sensorManager.unregisterListener(this);
            } catch (Exception ignored) {
            } finally {
                isRegistered = false;
            }
        }
    }

    /**
     * Evalúa si corresponde cambiar el modo de tema dada la lectura en lux y el modo actual,
     * respetando la banda de histéresis. Método estático puro para facilitar pruebas unitarias.
     *
     * @param lux             lectura actual del sensor en lux
     * @param currentlyDark   true si el modo oscuro está activo
     * @return Boolean.TRUE para cambiar a oscuro, Boolean.FALSE para claro, o null si no debe cambiar
     */
    @Nullable
    public static Boolean evaluateHysteresisDecision(float lux, boolean currentlyDark) {
        if (Float.isNaN(lux) || lux < 0f) {
            return null;
        }
        if (!currentlyDark && lux < DARK_THRESHOLD_LUX) {
            return Boolean.TRUE;
        }
        if (currentlyDark && lux > LIGHT_THRESHOLD_LUX) {
            return Boolean.FALSE;
        }
        // Dentro de la zona muerta [20..45] lux se conserva el tema actual sin parpadeos
        return null;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (event == null || event.values == null || event.values.length == 0) {
            return;
        }
        float lux = event.values[0];
        if (luxListener != null) {
            luxListener.onLuxChanged(lux);
        }

        if (!themePreferences.isAutoLightSensorEnabled()) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (now - lastSwitchElapsedMs < MIN_SWITCH_INTERVAL_MS) {
            return;
        }

        boolean currentlyDark = AppCompatDelegate.getDefaultNightMode() == AppCompatDelegate.MODE_NIGHT_YES;
        Boolean decision = evaluateHysteresisDecision(lux, currentlyDark);
        if (decision != null) {
            lastSwitchElapsedMs = now;
            int targetMode = decision
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO;
            if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
                AppCompatDelegate.setDefaultNightMode(targetMode);
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // No requiere acción específica para cambio de precisión del sensor de luz
    }
}
