package com.cuentasclaras.app.ui.dashboard;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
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
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.ui.map.ExpenseMapActivity;
import com.cuentasclaras.app.ui.profile.ProfileSettingsActivity;
import com.cuentasclaras.app.ui.savings.SavingsVaultActivity;
import com.cuentasclaras.app.ui.transactions.TransactionsActivity;
import com.cuentasclaras.app.util.CsvExporter;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.ImageUtils;
import com.cuentasclaras.app.util.MonthlySummaryCalculator;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Panel principal (Dashboard) de Cuentas Claras.
 * Integra foto de perfil circular, saldo SQLite, avance de presupuesto Firestore (ProgressBar),
 * gráficos PieChart/BarChart (MPAndroidChart), cálculo/exportación CSV en segundo plano (ExecutorService),
 * tabla resumen (TableLayout) y navegación por Intents explícitos e implícitos.
 */
public class DashboardActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_IS_NEW_USER = "extra_is_new_user";

    private ActivityDashboardBinding binding;
    private DashboardViewModel viewModel;
    private AuthRepository authRepository;
    private FirebaseUser currentUser;

    private MonthlySummaryCalculator.MonthlySummary latestSummary;
    private double latestBudgetLimit = 0.0;
    private boolean showingPieChart = true;
    private File lastExportedCsv;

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
        configureChartsBaseStyle();
        observeViewModel();
        setupNavigationListeners();
        setupAsyncAndChartListeners();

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

    private void configureChartsBaseStyle() {
        int chartTextColor = ContextCompat.getColor(this, R.color.chart_text);

        // Estilo Donut moderno (sin etiquetas apretadas dentro de los segmentos)
        binding.pieChartExpenses.getDescription().setEnabled(false);
        binding.pieChartExpenses.setNoDataText("Registra gastos para visualizar el análisis.");
        binding.pieChartExpenses.setNoDataTextColor(chartTextColor);
        binding.pieChartExpenses.setDrawEntryLabels(false);
        binding.pieChartExpenses.setUsePercentValues(true);
        binding.pieChartExpenses.setHoleRadius(60f);
        binding.pieChartExpenses.setTransparentCircleRadius(65f);
        binding.pieChartExpenses.setCenterText("Gastos\npor categoría");
        binding.pieChartExpenses.setCenterTextSize(13f);
        binding.pieChartExpenses.setCenterTextColor(chartTextColor);
        binding.pieChartExpenses.setHoleColor(Color.TRANSPARENT);
        binding.pieChartExpenses.setExtraOffsets(8f, 8f, 8f, 8f);
        binding.pieChartExpenses.getLegend().setTextColor(chartTextColor);
        binding.pieChartExpenses.getLegend().setTextSize(11f);
        binding.pieChartExpenses.getLegend().setWordWrapEnabled(true);

        binding.barChartExpenses.getDescription().setEnabled(false);
        binding.barChartExpenses.setNoDataText("Registra gastos para visualizar las barras.");
        binding.barChartExpenses.setNoDataTextColor(chartTextColor);
        binding.barChartExpenses.setDrawGridBackground(false);
        binding.barChartExpenses.getLegend().setEnabled(false);
        binding.barChartExpenses.getAxisRight().setEnabled(false);
        binding.barChartExpenses.getAxisLeft().setTextColor(chartTextColor);
        binding.barChartExpenses.getAxisLeft().setAxisMinimum(0f);
        binding.barChartExpenses.getAxisLeft().setGridColor(
                ContextCompat.getColor(this, R.color.card_stroke));
        XAxis xAxis = binding.barChartExpenses.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setTextColor(chartTextColor);
        xAxis.setDrawGridLines(false);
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

        viewModel.getMonthlySummary().observe(this, summary -> {
            if (summary == null) {
                return;
            }
            latestSummary = summary;
            binding.tvTotalIncome.setText(CurrencyFormatter.formatCurrency(summary.getTotalIncome()));
            binding.tvTotalExpense.setText(CurrencyFormatter.formatCurrency(summary.getTotalExpense()));
            binding.tvCurrentBalance.setText(CurrencyFormatter.formatCurrency(summary.getNetBalance()));

            binding.tvMonthlyMetrics.setText(String.format(Locale.getDefault(),
                    "Movimientos: %d · Recurrentes: %d · Valoración: %.1f ★ · Mayor gasto: %s",
                    summary.getTransactionCount(),
                    summary.getRecurringCount(),
                    summary.getAverageExpenseRating(),
                    summary.getTopExpenseCategory()));

            updateBudgetProgressBar();
            populateCategoryTable(summary);
            renderCharts(summary);
        });

        viewModel.getMonthlyBudgetLimit().observe(this, limit -> {
            latestBudgetLimit = limit != null ? limit : 0.0;
            updateBudgetProgressBar();
        });

        viewModel.getSavingsStats().observe(this, stats -> {
            if (stats == null) {
                return;
            }
            binding.tvDashboardSavingsSummary.setText(
                    "Ahorrado: " + CurrencyFormatter.formatCurrency(stats.getTotalVaultBalance())
                            + " · " + stats.getBadgeText());
        });

        viewModel.getExportedCsvFile().observe(this, file -> lastExportedCsv = file);

        viewModel.getBackgroundTaskState().observe(this, state -> {
            if (state == null) {
                return;
            }
            boolean loading = state.getStatus() == ResourceState.Status.LOADING;
            binding.pbBackgroundTask.setVisibility(loading ? View.VISIBLE : View.GONE);
            binding.btnRecalcSummary.setEnabled(!loading);
            binding.btnExportCsv.setEnabled(!loading);

            if (state.getStatus() == ResourceState.Status.SUCCESS && state.getMessage() != null) {
                Snackbar snackbar = Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_LONG);
                if ("CSV_EXPORTED".equals(state.getData()) && lastExportedCsv != null) {
                    snackbar.setAction("Compartir CSV", v -> shareCsvFile(lastExportedCsv));
                }
                snackbar.show();
            } else if (state.getStatus() == ResourceState.Status.ERROR && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });

        viewModel.getErrorMessage().observe(this, msg -> {
            if (msg != null && !msg.isEmpty()) {
                Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void updateBudgetProgressBar() {
        double expense = latestSummary != null ? latestSummary.getTotalExpense() : 0.0;
        if (latestBudgetLimit <= 0.0) {
            binding.pbBudgetProgress.setProgress(0);
            binding.tvBudgetStatusDetail.setText(
                    "Sin presupuesto para " + CurrencyFormatter.getCurrentMonthKey()
                            + ". Configúralo en Presupuestos y Metas.");
            return;
        }
        int pct = (int) Math.round((expense / latestBudgetLimit) * 100.0);
        binding.pbBudgetProgress.setProgress(Math.min(100, Math.max(0, pct)));
        String status = String.format(Locale.getDefault(),
                "%d%% usado (%s de %s)",
                pct,
                CurrencyFormatter.formatCurrency(expense),
                CurrencyFormatter.formatCurrency(latestBudgetLimit));
        if (pct > 100) {
            status += " · ¡Presupuesto superado!";
        }
        binding.tvBudgetStatusDetail.setText(status);
    }

    private void renderCharts(MonthlySummaryCalculator.MonthlySummary summary) {
        Map<String, MonthlySummaryCalculator.CategoryBreakdown> breakdown = summary.getExpensesByCategory();
        if (breakdown.isEmpty()) {
            binding.pieChartExpenses.clear();
            binding.barChartExpenses.clear();
            return;
        }

        List<Integer> palette = getCategoryColors();
        List<PieEntry> pieEntries = new ArrayList<>();
        List<BarEntry> barEntries = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        int idx = 0;
        for (MonthlySummaryCalculator.CategoryBreakdown item : breakdown.values()) {
            pieEntries.add(new PieEntry((float) item.getTotalAmount(), item.getCategory()));
            barEntries.add(new BarEntry(idx, (float) item.getTotalAmount()));
            labels.add(item.getCategory());
            idx++;
        }

        PieDataSet pieDataSet = new PieDataSet(pieEntries, "");
        pieDataSet.setColors(palette);
        pieDataSet.setValueTextColor(Color.WHITE);
        pieDataSet.setValueTextSize(11f);
        pieDataSet.setSliceSpace(3f);
        PieData pieData = new PieData(pieDataSet);
        pieData.setValueFormatter(new PercentFormatter(binding.pieChartExpenses));
        binding.pieChartExpenses.setData(pieData);
        binding.pieChartExpenses.animateY(600);
        binding.pieChartExpenses.invalidate();

        BarDataSet barDataSet = new BarDataSet(barEntries, "Gastos");
        barDataSet.setColors(palette);
        barDataSet.setValueTextColor(ContextCompat.getColor(this, R.color.chart_text));
        barDataSet.setValueTextSize(11f);
        BarData barData = new BarData(barDataSet);
        barData.setBarWidth(0.6f);
        binding.barChartExpenses.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        binding.barChartExpenses.getXAxis().setLabelCount(labels.size());
        binding.barChartExpenses.setData(barData);
        binding.barChartExpenses.animateY(500);
        binding.barChartExpenses.invalidate();
    }

    private List<Integer> getCategoryColors() {
        List<Integer> colors = new ArrayList<>();
        colors.add(ContextCompat.getColor(this, R.color.cat_food));
        colors.add(ContextCompat.getColor(this, R.color.cat_transport));
        colors.add(ContextCompat.getColor(this, R.color.cat_housing));
        colors.add(ContextCompat.getColor(this, R.color.cat_health));
        colors.add(ContextCompat.getColor(this, R.color.cat_leisure));
        colors.add(ContextCompat.getColor(this, R.color.cat_education));
        colors.add(ContextCompat.getColor(this, R.color.cat_other));
        return colors;
    }

    private void populateCategoryTable(MonthlySummaryCalculator.MonthlySummary summary) {
        int childCount = binding.tableCategorySummary.getChildCount();
        if (childCount > 1) {
            binding.tableCategorySummary.removeViews(1, childCount - 1);
        }

        Map<String, MonthlySummaryCalculator.CategoryBreakdown> breakdown = summary.getExpensesByCategory();
        int textColor = ContextCompat.getColor(this, R.color.md_on_surface);
        if (breakdown.isEmpty()) {
            TableRow emptyRow = new TableRow(this);
            emptyRow.setPadding(8, 12, 8, 8);
            TextView tv = new TextView(this);
            tv.setText("Sin gastos registrados aún.");
            tv.setTextColor(ContextCompat.getColor(this, R.color.md_on_surface_variant));
            emptyRow.addView(tv);
            binding.tableCategorySummary.addView(emptyRow);
            return;
        }

        int rowIndex = 0;
        int stripeColor = ContextCompat.getColor(this, R.color.md_surface_elevated);
        int primaryAccent = ContextCompat.getColor(this, R.color.md_primary);
        for (MonthlySummaryCalculator.CategoryBreakdown cb : breakdown.values()) {
            TableRow row = new TableRow(this);
            row.setPadding(10, 12, 10, 12);
            if (rowIndex % 2 == 1) {
                row.setBackgroundColor(stripeColor);
            }
            row.addView(makeTableCell(cb.getCategory(), textColor, Gravity.START));
            row.addView(makeTableCell(String.valueOf(cb.getCount()), textColor, Gravity.CENTER));
            row.addView(makeTableCell(CurrencyFormatter.formatCurrency(cb.getTotalAmount()), textColor, Gravity.END));
            row.addView(makeTableCell(String.format(Locale.getDefault(), "%.0f%%", cb.getPercentage()),
                    primaryAccent, Gravity.END));
            binding.tableCategorySummary.addView(row);
            rowIndex++;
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

    private void setupAsyncAndChartListeners() {
        binding.btnToggleChartType.setOnClickListener(v -> {
            showingPieChart = !showingPieChart;
            binding.pieChartExpenses.setVisibility(showingPieChart ? View.VISIBLE : View.GONE);
            binding.barChartExpenses.setVisibility(showingPieChart ? View.GONE : View.VISIBLE);
            binding.btnToggleChartType.setText(showingPieChart ? "Ver Barras" : "Ver Torta");
        });

        binding.btnRecalcSummary.setOnClickListener(v -> viewModel.recalculateSummaryInBackground());
        binding.btnExportCsv.setOnClickListener(v -> viewModel.exportCsvInBackground());
        binding.btnShareSummary.setOnClickListener(v -> shareMonthlySummaryText());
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
            double expenseTotal = latestSummary != null ? latestSummary.getTotalExpense() : 0.0;
            Intent intent = new Intent(this, BudgetsGoalsActivity.class);
            intent.putExtra(BudgetsGoalsActivity.EXTRA_CURRENT_MONTH, CurrencyFormatter.getCurrentMonthKey());
            intent.putExtra(BudgetsGoalsActivity.EXTRA_MONTH_EXPENSE_TOTAL, expenseTotal);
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

        // Intent explícito #5: Dashboard -> Bóveda de Ahorros
        View.OnClickListener openSavingsListener = v -> {
            Intent intent = new Intent(this, SavingsVaultActivity.class);
            intent.putExtra(SavingsVaultActivity.EXTRA_USER_NAME,
                    currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "Usuario");
            startActivity(intent);
        };
        binding.cardSavingsShortcut.setOnClickListener(openSavingsListener);
        binding.btnOpenSavings.setOnClickListener(openSavingsListener);

        binding.btnQuickLogout.setOnClickListener(v -> {
            authRepository.logout();
            redirectToLogin();
        });
    }

    /**
     * Intent implícito #3: Compartir resumen mensual en texto plano (ACTION_SEND).
     */
    private void shareMonthlySummaryText() {
        MonthlySummaryCalculator.MonthlySummary summary = latestSummary != null
                ? latestSummary
                : MonthlySummaryCalculator.calculate(new ArrayList<>());
        try {
            Intent sendIntent = new Intent(Intent.ACTION_SEND);
            sendIntent.setType("text/plain");
            sendIntent.putExtra(Intent.EXTRA_SUBJECT, "Resumen financiero - Cuentas Claras");
            sendIntent.putExtra(Intent.EXTRA_TEXT,
                    summary.toShareableText(CurrencyFormatter.getCurrentMonthKey()));
            startActivity(Intent.createChooser(sendIntent, "Compartir resumen con..."));
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(),
                    "No se pudo abrir el selector para compartir.",
                    Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Comparte el archivo CSV generado en segundo plano mediante FileProvider + ACTION_SEND.
     */
    private void shareCsvFile(File csvFile) {
        try {
            Uri csvUri = CsvExporter.getShareableUri(this, csvFile);
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/csv");
            shareIntent.putExtra(Intent.EXTRA_STREAM, csvUri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Exportación CSV - Cuentas Claras");
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Compartir archivo CSV..."));
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(),
                    "No se pudo compartir el archivo CSV: " + e.getMessage(),
                    Snackbar.LENGTH_LONG).show();
        }
    }

    private void openProfileScreen() {
        double currentBal = latestSummary != null ? latestSummary.getNetBalance() : 0.0;
        Intent intent = new Intent(this, ProfileSettingsActivity.class);
        intent.putExtra(ProfileSettingsActivity.EXTRA_USER_EMAIL,
                currentUser.getEmail() != null ? currentUser.getEmail() : "");
        intent.putExtra(ProfileSettingsActivity.EXTRA_CURRENT_BALANCE, currentBal);
        startActivity(intent);
    }

    private void redirectToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
