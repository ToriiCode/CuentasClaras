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
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.LiveValidationWatcher;
import com.google.android.material.snackbar.Snackbar;

/**
 * Pantalla de autenticación que permite iniciar sesión o registrar una cuenta nueva
 * con validación en tiempo real mientras el usuario escribe en cada campo.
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

        if (savedInstanceState != null) {
            isRegisterMode = savedInstanceState.getBoolean(STATE_REGISTER_MODE, false);
        }

        viewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        updateModeUi();
        setupLiveValidation();
        setupListeners();
        observeViewModel();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_REGISTER_MODE, isRegisterMode);
    }

    /**
     * Activa validaciones instantáneas en cada TextInputLayout mientras el usuario escribe.
     */
    private void setupLiveValidation() {
        binding.etFullName.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (isRegisterMode) {
                validateFullNameField(text);
            }
        }));

        binding.etEmail.addTextChangedListener(new LiveValidationWatcher(this::validateEmailField));

        binding.etPassword.addTextChangedListener(new LiveValidationWatcher(text -> {
            validatePasswordField(text);
            if (isRegisterMode && !getTextSafe(binding.etConfirmPassword.getText()).isEmpty()) {
                validateConfirmPasswordField(text, getTextSafe(binding.etConfirmPassword.getText()));
            }
        }));

        binding.etConfirmPassword.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (isRegisterMode) {
                validateConfirmPasswordField(getTextSafe(binding.etPassword.getText()), text);
            }
        }));
    }

    private boolean validateFullNameField(String fullName) {
        if (!InputValidator.isNotBlank(fullName)) {
            binding.tilFullName.setError("Campo obligatorio");
            return false;
        }
        if (fullName.trim().length() < 2) {
            binding.tilFullName.setError("Ingresa al menos 2 caracteres");
            return false;
        }
        binding.tilFullName.setError(null);
        return true;
    }

    private boolean validateEmailField(String email) {
        if (!InputValidator.isNotBlank(email)) {
            binding.tilEmail.setError("Campo obligatorio");
            return false;
        }
        if (!InputValidator.isValidEmail(email)) {
            binding.tilEmail.setError("Formato inválido (ej. nombre@correo.cl)");
            return false;
        }
        binding.tilEmail.setError(null);
        return true;
    }

    private boolean validatePasswordField(String password) {
        if (password == null || password.isEmpty()) {
            binding.tilPassword.setError("Campo obligatorio");
            return false;
        }
        if (!InputValidator.isValidPassword(password)) {
            int remaining = 6 - password.length();
            binding.tilPassword.setError("Mínimo 6 caracteres (faltan " + remaining + ")");
            return false;
        }
        binding.tilPassword.setError(null);
        return true;
    }

    private boolean validateConfirmPasswordField(String password, String confirmPassword) {
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            binding.tilConfirmPassword.setError("Campo obligatorio");
            return false;
        }
        if (!InputValidator.passwordsMatch(password, confirmPassword)) {
            binding.tilConfirmPassword.setError("Las contraseñas no coinciden");
            return false;
        }
        binding.tilConfirmPassword.setError(null);
        return true;
    }

    private void setupListeners() {
        binding.btnToggleMode.setOnClickListener(v -> {
            isRegisterMode = !isRegisterMode;
            clearErrors();
            updateModeUi();
        });

        binding.btnSubmitAuth.setOnClickListener(v -> {
            String email = getTextSafe(binding.etEmail.getText());
            String password = getTextSafe(binding.etPassword.getText());

            boolean emailOk = validateEmailField(email);
            boolean passOk = validatePasswordField(password);

            if (isRegisterMode) {
                String fullName = getTextSafe(binding.etFullName.getText());
                String confirmPassword = getTextSafe(binding.etConfirmPassword.getText());
                boolean nameOk = validateFullNameField(fullName);
                boolean confirmOk = validateConfirmPasswordField(password, confirmPassword);
                if (!nameOk || !emailOk || !passOk || !confirmOk) {
                    return;
                }
                viewModel.register(fullName, email, password, confirmPassword);
            } else {
                if (!emailOk || !passOk) {
                    return;
                }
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
