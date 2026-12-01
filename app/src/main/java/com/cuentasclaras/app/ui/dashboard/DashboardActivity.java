package com.cuentasclaras.app.ui.dashboard;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivityDashboardBinding;
import com.cuentasclaras.app.ui.auth.LoginActivity;
import com.cuentasclaras.app.ui.budgets.BudgetsGoalsActivity;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.map.ExpenseMapActivity;
import com.cuentasclaras.app.ui.profile.ProfileSettingsActivity;
import com.cuentasclaras.app.ui.transactions.TransactionsActivity;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.ImageUtils;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Panel principal (Dashboard) de Cuentas Claras.
 * Muestra la foto de perfil circular, saldo SQLite, avance del presupuesto Firestore (ProgressBar),
 * resumen por categoría en TableLayout y navegación mediante Intents explícitos con putExtra.
 */
public class DashboardActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_IS_NEW_USER = "extra_is_new_user";

    private ActivityDashboardBinding binding;
    private DashboardViewModel viewModel;
    private AuthRepository authRepository;
    private FirebaseUser currentUser;

    private double latestBalance = 0.0;
    private double latestExpenseTotal = 0.0;
    private double latestBudgetLimit = 0.0;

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

        viewModel.getTotalExpense().observe(this, expense -> {
            latestExpenseTotal = expense != null ? expense : 0.0;
            binding.tvTotalExpense.setText(CurrencyFormatter.formatCurrency(latestExpenseTotal));
            updateBudgetProgressBar();
        });

        viewModel.getMonthlyBudgetLimit().observe(this, limit -> {
            latestBudgetLimit = limit != null ? limit : 0.0;
            updateBudgetProgressBar();
        });

        viewModel.getBalance().observe(this, bal -> {
            latestBalance = bal != null ? bal : 0.0;
            binding.tvCurrentBalance.setText(CurrencyFormatter.formatCurrency(latestBalance));
        });

        viewModel.getTransactions().observe(this, this::populateCategoryTable);

        viewModel.getErrorMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void updateBudgetProgressBar() {
        if (latestBudgetLimit <= 0.0) {
            binding.pbBudgetProgress.setProgress(0);
            binding.tvBudgetStatusDetail.setText(
                    "Sin presupuesto para " + CurrencyFormatter.getCurrentMonthKey()
                            + ". Configúralo en Presupuestos y Metas.");
            return;
        }
        int pct = (int) Math.round((latestExpenseTotal / latestBudgetLimit) * 100.0);
        binding.pbBudgetProgress.setProgress(Math.min(100, Math.max(0, pct)));
        String status = String.format(Locale.getDefault(),
                "%d%% usado (%s de %s)",
                pct,
                CurrencyFormatter.formatCurrency(latestExpenseTotal),
                CurrencyFormatter.formatCurrency(latestBudgetLimit));
        if (pct > 100) {
            status += " · ¡Presupuesto superado!";
        }
        binding.tvBudgetStatusDetail.setText(status);
    }

    /**
     * Pobla dinámicamente el TableLayout con el desglose de gastos por categoría.
     */
    private void populateCategoryTable(List<Transaction> list) {
        // Conservamos únicamente la fila de encabezado (índice 0)
        int childCount = binding.tableCategorySummary.getChildCount();
        if (childCount > 1) {
            binding.tableCategorySummary.removeViews(1, childCount - 1);
        }

        Map<String, double[]> totalsByCategory = new LinkedHashMap<>();
        double totalExpenses = 0.0;
        if (list != null) {
            for (Transaction tx : list) {
                if (tx.isExpense()) {
                    double[] agg = totalsByCategory.get(tx.getCategory());
                    if (agg == null) {
                        agg = new double[]{0.0, 0.0};
                        totalsByCategory.put(tx.getCategory(), agg);
                    }
                    agg[0] += 1;
                    agg[1] += tx.getAmount();
                    totalExpenses += tx.getAmount();
                }
            }
        }

        int textColor = ContextCompat.getColor(this, R.color.md_on_surface);
        if (totalsByCategory.isEmpty()) {
            TableRow emptyRow = new TableRow(this);
            emptyRow.setPadding(8, 12, 8, 8);
            TextView tv = new TextView(this);
            tv.setText("Sin gastos registrados aún.");
            tv.setTextColor(ContextCompat.getColor(this, R.color.md_on_surface_variant));
            emptyRow.addView(tv);
            binding.tableCategorySummary.addView(emptyRow);
            return;
        }

        for (Map.Entry<String, double[]> entry : totalsByCategory.entrySet()) {
            TableRow row = new TableRow(this);
            row.setPadding(6, 8, 6, 8);

            int count = (int) entry.getValue()[0];
            double sum = entry.getValue()[1];
            double pct = totalExpenses > 0 ? (sum / totalExpenses) * 100.0 : 0.0;

            row.addView(makeTableCell(entry.getKey(), textColor, Gravity.START));
            row.addView(makeTableCell(String.valueOf(count), textColor, Gravity.CENTER));
            row.addView(makeTableCell(CurrencyFormatter.formatCurrency(sum), textColor, Gravity.END));
            row.addView(makeTableCell(String.format(Locale.getDefault(), "%.0f%%", pct), textColor, Gravity.END));

            binding.tableCategorySummary.addView(row);
        }
    }

    private TextView makeTableCell(String text, int color, int gravity) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(12f);
        tv.setGravity(gravity);
        tv.setPadding(6, 2, 6, 2);
        return tv;
    }

    private void setupNavigationListeners() {
        // Intent explícito #1: Dashboard -> Movimientos (SQLite)
        binding.btnOpenTransactions.setOnClickListener(v -> {
            Intent intent = new Intent(this, TransactionsActivity.class);
            intent.putExtra(TransactionsActivity.EXTRA_FILTER_TYPE, Transaction.TYPE_EXPENSE);
            intent.putExtra(TransactionsActivity.EXTRA_OPEN_FORM, true);
            startActivity(intent);
        });

        // Intent explícito #2: Dashboard -> Presupuestos y Metas (Firestore)
        binding.btnOpenBudgets.setOnClickListener(v -> {
            Intent intent = new Intent(this, BudgetsGoalsActivity.class);
            intent.putExtra(BudgetsGoalsActivity.EXTRA_CURRENT_MONTH, CurrencyFormatter.getCurrentMonthKey());
            intent.putExtra(BudgetsGoalsActivity.EXTRA_MONTH_EXPENSE_TOTAL, latestExpenseTotal);
            startActivity(intent);
        });

        // Intent explícito #3: Dashboard -> Perfil y Ajustes
        binding.btnOpenProfile.setOnClickListener(v -> openProfileScreen());
        binding.ivDashboardAvatar.setOnClickListener(v -> openProfileScreen());

        // Intent explícito #4: Dashboard -> Mapa de gastos (osmdroid)
        binding.btnOpenMap.setOnClickListener(v -> {
            Intent intent = new Intent(this, ExpenseMapActivity.class);
            intent.putExtra(ExpenseMapActivity.EXTRA_FOCUS_TITLE, "Mis gastos en el mapa");
            startActivity(intent);
        });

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
