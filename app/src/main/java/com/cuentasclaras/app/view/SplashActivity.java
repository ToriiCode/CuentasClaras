package com.cuentasclaras.app.view;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.cuentasclaras.app.data.AppPreferences;
import com.cuentasclaras.app.data.FirebaseManager;
import com.cuentasclaras.app.databinding.ActivitySplashBinding;

/**
 * Pantalla de carga inicial: aplica el tema guardado y verifica sesión activa en Firebase Auth.
 */
public class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable navigationRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        new AppPreferences(this).applySavedManualThemeIfNeeded();
        super.onCreate(savedInstanceState);
        ActivitySplashBinding binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        FirebaseManager firebase = new FirebaseManager();
        navigationRunnable = () -> {
            Intent next;
            if (firebase.hasActiveSession()) {
                next = new Intent(this, DashboardActivity.class);
                next.putExtra(DashboardActivity.EXTRA_IS_NEW_USER, false);
            } else {
                next = new Intent(this, LoginActivity.class);
            }
            startActivity(next);
            finish();
        };
        handler.postDelayed(navigationRunnable, 900L);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (navigationRunnable != null) handler.removeCallbacks(navigationRunnable);
    }
}
