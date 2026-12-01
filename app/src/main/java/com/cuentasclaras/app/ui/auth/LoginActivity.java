package com.cuentasclaras.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.databinding.ActivityLoginBinding;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.ui.dashboard.DashboardActivity;
import com.google.android.material.snackbar.Snackbar;

/**
 * Pantalla de autenticación que permite iniciar sesión o registrar una cuenta nueva
 * con correo electrónico y contraseña en Firebase Authentication.
 */
public class LoginActivity extends BaseSensorThemeActivity {

    private static final String STATE_REGISTER_MODE = "state_register_mode";

    private ActivityLoginBinding binding;
    private AuthViewModel viewModel;
    private boolean isRegisterMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Restauramos el modo login/registro si hubo rotación de pantalla
        if (savedInstanceState != null) {
            isRegisterMode = savedInstanceState.getBoolean(STATE_REGISTER_MODE, false);
        }

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        updateModeUi();
        setupListeners();
        observeViewModel();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_REGISTER_MODE, isRegisterMode);
    }

    private void setupListeners() {
        binding.btnToggleMode.setOnClickListener(v -> {
            isRegisterMode = !isRegisterMode;
            clearErrors();
            updateModeUi();
        });

        binding.btnSubmitAuth.setOnClickListener(v -> {
            clearErrors();
            String email = getTextSafe(binding.etEmail.getText());
            String password = getTextSafe(binding.etPassword.getText());

            if (isRegisterMode) {
                String fullName = getTextSafe(binding.etFullName.getText());
                String confirmPassword = getTextSafe(binding.etConfirmPassword.getText());
                viewModel.register(fullName, email, password, confirmPassword);
            } else {
                viewModel.login(email, password);
            }
        });
    }

    private void observeViewModel() {
        viewModel.getAuthState().observe(this, state -> {
            if (state == null) {
                return;
            }
            if (state.getStatus() == ResourceState.Status.LOADING) {
                setLoading(true);
            } else if (state.getStatus() == ResourceState.Status.SUCCESS) {
                setLoading(false);
                // Navegamos al Dashboard usando Intent explícito con putExtra
                Intent intent = new Intent(LoginActivity.this, DashboardActivity.class);
                intent.putExtra(DashboardActivity.EXTRA_IS_NEW_USER, isRegisterMode);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else if (state.getStatus() == ResourceState.Status.ERROR) {
                setLoading(false);
                String msg = state.getMessage() != null ? state.getMessage() : "Error al autenticar.";
                Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void updateModeUi() {
        if (isRegisterMode) {
            binding.tvModeTitle.setText(R.string.register_title);
            binding.tilFullName.setVisibility(View.VISIBLE);
            binding.tilConfirmPassword.setVisibility(View.VISIBLE);
            binding.btnSubmitAuth.setText(R.string.btn_register);
            binding.btnToggleMode.setText(R.string.toggle_to_login);
        } else {
            binding.tvModeTitle.setText(R.string.login_title);
            binding.tilFullName.setVisibility(View.GONE);
            binding.tilConfirmPassword.setVisibility(View.GONE);
            binding.btnSubmitAuth.setText(R.string.btn_login);
            binding.btnToggleMode.setText(R.string.toggle_to_register);
        }
    }

    private void setLoading(boolean loading) {
        binding.pbAuthLoading.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnSubmitAuth.setEnabled(!loading);
        binding.btnToggleMode.setEnabled(!loading);
    }

    private void clearErrors() {
        binding.tilFullName.setError(null);
        binding.tilEmail.setError(null);
        binding.tilPassword.setError(null);
        binding.tilConfirmPassword.setError(null);
    }

    private String getTextSafe(CharSequence text) {
        return text != null ? text.toString() : "";
    }
}
