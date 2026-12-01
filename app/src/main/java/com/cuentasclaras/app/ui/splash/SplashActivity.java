package com.cuentasclaras.app.ui.splash;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.cuentasclaras.app.data.local.ThemePreferences;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivitySplashBinding;
import com.cuentasclaras.app.ui.auth.LoginActivity;
import com.cuentasclaras.app.ui.dashboard.DashboardActivity;

/**
 * Pantalla de bienvenida (Splash) que aplica la preferencia de tema almacenada y
 * verifica si existe una sesión activa de Firebase Authentication para redirigir al usuario.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MS = 900L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable navigationRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Aplicamos el tema manual guardado antes de inflar la interfaz
        new ThemePreferences(this).applySavedManualThemeIfNeeded();

        super.onCreate(savedInstanceState);
        ActivitySplashBinding binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        AuthRepository authRepository = new AuthRepository();
        navigationRunnable = () -> {
            Intent nextIntent;
            if (authRepository.hasActiveSession()) {
                nextIntent = new Intent(SplashActivity.this, DashboardActivity.class);
                nextIntent.putExtra(DashboardActivity.EXTRA_IS_NEW_USER, false);
            } else {
                nextIntent = new Intent(SplashActivity.this, LoginActivity.class);
            }
            startActivity(nextIntent);
            finish();
        };
        handler.postDelayed(navigationRunnable, SPLASH_DELAY_MS);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Cancelamos el callback pendiente para evitar fugas de memoria o navegación tardía
        if (navigationRunnable != null) {
            handler.removeCallbacks(navigationRunnable);
        }
    }
}
