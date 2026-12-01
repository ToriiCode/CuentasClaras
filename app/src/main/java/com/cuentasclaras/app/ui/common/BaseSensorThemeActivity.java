package com.cuentasclaras.app.ui.common;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.cuentasclaras.app.util.LightSensorThemeManager;

/**
 * Activity base que integra el ciclo de vida del sensor de luminosidad:
 * registra el SensorEventListener en onResume() y lo libera en onPause().
 */
public abstract class BaseSensorThemeActivity extends AppCompatActivity {

    protected LightSensorThemeManager lightSensorThemeManager;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lightSensorThemeManager = new LightSensorThemeManager(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lightSensorThemeManager != null) {
            lightSensorThemeManager.start();
        }
    }

    @Override
    protected void onPause() {
        if (lightSensorThemeManager != null) {
            lightSensorThemeManager.stop();
        }
        super.onPause();
    }
}
