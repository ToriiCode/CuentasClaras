package com.cuentasclaras.app.ui.dashboard;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivityDashboardBinding;
import com.cuentasclaras.app.ui.auth.LoginActivity;
import com.cuentasclaras.app.ui.profile.ProfileSettingsActivity;
import com.cuentasclaras.app.ui.transactions.TransactionsActivity;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.ImageUtils;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

/**
 * Panel principal (Dashboard) de Cuentas Claras.
 * Muestra la foto de perfil circular, saldo calculado desde SQLite, avance del presupuesto
 * y navegación mediante Intents explícitos con putExtra hacia los módulos de la app.
 */
public class DashboardActivity extends AppCompatActivity {

    public static final String EXTRA_IS_NEW_USER = "extra_is_new_user";

    private ActivityDashboardBinding binding;
    private DashboardViewModel viewModel;
    private AuthRepository authRepository;
    private FirebaseUser currentUser;
    private double latestBalance = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityDashboardBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authRepository = new AuthRepository();
        currentUser = authRepository.getCurrentUser();

        if (currentUser == null) {
            redirectToLogin();
            return;
        }

        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);
        observeViewModel();
        setupNavigationListeners();

        boolean isNewUser = getIntent().getBooleanExtra(EXTRA_IS_NEW_USER, false);
        if (isNewUser) {
            Snackbar.make(binding.getRoot(),
                    "¡Bienvenido a Cuentas Claras! Comienza registrando tus movimientos.",
                    Snackbar.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentUser != null) {
            // Refrescamos perfil local (foto) y movimientos SQLite cada vez que regresa al Dashboard
            viewModel.loadDashboardData(
                    currentUser.getUid(),
                    currentUser.getDisplayName(),
                    currentUser.getEmail());
        }
    }

    private void observeViewModel() {
        viewModel.getUserProfile().observe(this, profile -> {
            if (profile == null) {
                return;
            }
            binding.tvDashboardGreeting.setText(
                    getString(R.string.dashboard_greeting, profile.getDisplayName()));
            binding.tvDashboardEmail.setText(profile.getEmail());

            Bitmap avatar = ImageUtils.loadProfileBitmap(profile.getPhotoPath());
            if (avatar != null) {
                binding.ivDashboardAvatar.setImageBitmap(avatar);
            } else {
                binding.ivDashboardAvatar.setImageResource(R.drawable.ic_avatar_placeholder);
            }
        });

        viewModel.getTotalIncome().observe(this, income ->
                binding.tvTotalIncome.setText(CurrencyFormatter.formatCurrency(income != null ? income : 0.0)));

        viewModel.getTotalExpense().observe(this, expense ->
                binding.tvTotalExpense.setText(CurrencyFormatter.formatCurrency(expense != null ? expense : 0.0)));

        viewModel.getBalance().observe(this, bal -> {
            latestBalance = bal != null ? bal : 0.0;
            binding.tvCurrentBalance.setText(CurrencyFormatter.formatCurrency(latestBalance));
        });

        viewModel.getErrorMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void setupNavigationListeners() {
        // Intent explícito #1: Dashboard -> Movimientos (SQLite) con putExtra
        binding.btnOpenTransactions.setOnClickListener(v -> {
            Intent intent = new Intent(this, TransactionsActivity.class);
            intent.putExtra(TransactionsActivity.EXTRA_FILTER_TYPE, Transaction.TYPE_EXPENSE);
            intent.putExtra(TransactionsActivity.EXTRA_OPEN_FORM, true);
            startActivity(intent);
        });

        // Intent explícito #2: Dashboard -> Perfil y Ajustes con putExtra (también al tocar el avatar)
        binding.btnOpenProfile.setOnClickListener(v -> openProfileScreen());
        binding.ivDashboardAvatar.setOnClickListener(v -> openProfileScreen());

        binding.btnOpenBudgets.setOnClickListener(v ->
                Snackbar.make(binding.getRoot(),
                        "Módulo de Presupuestos y Metas (Firestore) se habilitará en la Etapa 3.",
                        Snackbar.LENGTH_SHORT).show());

        binding.btnOpenMap.setOnClickListener(v ->
                Snackbar.make(binding.getRoot(),
                        "Módulo de Mapa de Gastos (osmdroid) se habilitará en la Etapa 4.",
                        Snackbar.LENGTH_SHORT).show());

        binding.btnQuickLogout.setOnClickListener(v -> {
            authRepository.logout();
            redirectToLogin();
        });
    }

    private void openProfileScreen() {
        Intent intent = new Intent(this, ProfileSettingsActivity.class);
        intent.putExtra(ProfileSettingsActivity.EXTRA_USER_EMAIL,
                currentUser.getEmail() != null ? currentUser.getEmail() : "");
        intent.putExtra(ProfileSettingsActivity.EXTRA_CURRENT_BALANCE, latestBalance);
        startActivity(intent);
    }

    private void redirectToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
