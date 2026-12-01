package com.cuentasclaras.app.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivityDashboardBinding;
import com.cuentasclaras.app.ui.auth.LoginActivity;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

/**
 * Panel principal (Dashboard) de Cuentas Claras.
 * Muestra la sesión actual, el saldo consolidado, el avance del presupuesto mensual y
 * accesos a los módulos de Gastos, Presupuestos/Metas, Mapa y Perfil/Ajustes.
 */
public class DashboardActivity extends AppCompatActivity {

    public static final String EXTRA_IS_NEW_USER = "extra_is_new_user";

    private ActivityDashboardBinding binding;
    private AuthRepository authRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authRepository = new AuthRepository();
        FirebaseUser user = authRepository.getCurrentUser();

        if (user == null) {
            redirectToLogin();
            return;
        }

        String displayName = (user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty())
                ? user.getDisplayName()
                : "Usuario";
        binding.tvDashboardGreeting.setText(getString(R.string.dashboard_greeting, displayName));
        binding.tvDashboardEmail.setText(user.getEmail() != null ? user.getEmail() : "");

        boolean isNewUser = getIntent().getBooleanExtra(EXTRA_IS_NEW_USER, false);
        if (isNewUser) {
            Snackbar.make(binding.getRoot(),
                    "¡Bienvenido a Cuentas Claras! Comienza registrando tus movimientos.",
                    Snackbar.LENGTH_LONG).show();
        }

        binding.btnQuickLogout.setOnClickListener(v -> {
            authRepository.logout();
            redirectToLogin();
        });
    }

    private void redirectToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
