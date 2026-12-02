package com.cuentasclaras.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.AppExecutors;
import com.cuentasclaras.app.data.DatabaseHelper;
import com.cuentasclaras.app.data.FirebaseManager;
import com.cuentasclaras.app.model.Budget;
import com.cuentasclaras.app.model.SavingsEntry;
import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.model.UserProfile;
import com.cuentasclaras.app.util.FinanceUtils;
import com.cuentasclaras.app.util.InputValidator;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel del Dashboard principal (MVVM).
 * Integra SQLite (perfil, movimientos y ahorros), Firestore (presupuestos) y tareas en 2.º plano.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final DatabaseHelper db;
    private final FirebaseManager firebase;
    private final AppExecutors executors;

    private final MutableLiveData<UserProfile> userProfile = new MutableLiveData<>();
    private final MutableLiveData<List<Transaction>> transactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<FinanceUtils.MonthlySummary> monthlySummary = new MutableLiveData<>();
    private final MutableLiveData<FinanceUtils.SavingsStats> savingsStats = new MutableLiveData<>();
    private final MutableLiveData<Double> monthlyBudgetLimit = new MutableLiveData<>(0.0);
    private final MutableLiveData<ResourceState<String>> backgroundTaskState =
            new MutableLiveData<>(ResourceState.idle());
    private final MutableLiveData<File> exportedCsvFile = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        this.db = DatabaseHelper.getInstance(application);
        this.firebase = new FirebaseManager();
        this.executors = AppExecutors.getInstance();
    }

    public LiveData<UserProfile> getUserProfile() { return userProfile; }
    public LiveData<FinanceUtils.MonthlySummary> getMonthlySummary() { return monthlySummary; }
    public LiveData<FinanceUtils.SavingsStats> getSavingsStats() { return savingsStats; }
    public LiveData<Double> getMonthlyBudgetLimit() { return monthlyBudgetLimit; }
    public LiveData<ResourceState<String>> getBackgroundTaskState() { return backgroundTaskState; }
    public LiveData<File> getExportedCsvFile() { return exportedCsvFile; }
    public LiveData<String> getErrorMessage() { return errorMessage; }

    public void loadDashboardData(@NonNull String userId, @Nullable String fallbackName, @Nullable String email) {
        executors.diskIO().execute(() -> {
            try {
                // 1. Perfil local (SQLite)
                UserProfile profile = db.getUserProfile(userId);
                if (profile == null) {
                    String safeName = InputValidator.isNotBlank(fallbackName) ? fallbackName.trim() : "Usuario";
                    profile = new UserProfile(userId, safeName, email != null ? email : "", null, "CLP", System.currentTimeMillis());
                    db.upsertUserProfile(profile);
                }
                final UserProfile loadedProfile = profile;

                // 2. Movimientos y bóveda de ahorros (SQLite)
                List<Transaction> txList = db.getTransactionsByUser(userId);
                List<SavingsEntry> savList = db.getSavingsByUser(userId);
                FinanceUtils.MonthlySummary summary = FinanceUtils.calculateMonthlySummary(txList);
                FinanceUtils.SavingsStats savStats = FinanceUtils.calculateSavingsStats(savList, System.currentTimeMillis());

                executors.mainThread().execute(() -> {
                    userProfile.setValue(loadedProfile);
                    transactions.setValue(txList);
                    monthlySummary.setValue(summary);
                    savingsStats.setValue(savStats);
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        errorMessage.setValue("Error al cargar datos locales: " + e.getMessage()));
            }
        });

        // 3. Presupuesto mensual desde Cloud Firestore
        String currentMonth = FinanceUtils.getCurrentMonthKey();
        firebase.loadBudgets(userId, new FirebaseManager.Callback<List<Budget>>() {
            @Override public void onSuccess(List<Budget> budgets) {
                double monthTotal = 0.0;
                for (Budget b : budgets) {
                    if (currentMonth.equals(b.getMonth())) monthTotal += b.getLimitAmount();
                }
                monthlyBudgetLimit.setValue(monthTotal);
            }
            @Override public void onError(@NonNull String message) {
                // Mantiene operación offline local
            }
        });
    }

    /** Recalcula el resumen mensual en segundo plano (ExecutorService) mostrando ProgressBar. */
    public void recalculateSummaryInBackground() {
        List<Transaction> snapshot = new ArrayList<>(
                transactions.getValue() != null ? transactions.getValue() : new ArrayList<>());
        backgroundTaskState.setValue(ResourceState.loading());

        executors.background().execute(() -> {
            try {
                FinanceUtils.MonthlySummary summary = FinanceUtils.calculateMonthlySummary(snapshot);
                executors.mainThread().execute(() -> {
                    monthlySummary.setValue(summary);
                    backgroundTaskState.setValue(ResourceState.success("SUMMARY_DONE",
                            "Resumen mensual recalculado en segundo plano ("
                                    + summary.getTransactionCount() + " movimientos)."));
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        backgroundTaskState.setValue(ResourceState.error("Error al calcular resumen: " + e.getMessage())));
            }
        });
    }

    /** Exporta movimientos a archivo CSV en segundo plano (ExecutorService). */
    public void exportCsvInBackground() {
        List<Transaction> current = transactions.getValue();
        if (current == null || current.isEmpty()) {
            backgroundTaskState.setValue(ResourceState.error("No hay movimientos para exportar a CSV."));
            return;
        }
        List<Transaction> snapshot = new ArrayList<>(current);
        backgroundTaskState.setValue(ResourceState.loading());

        executors.background().execute(() -> {
            try {
                File csv = FinanceUtils.exportTransactionsToCsv(getApplication(), snapshot);
                executors.mainThread().execute(() -> {
                    exportedCsvFile.setValue(csv);
                    backgroundTaskState.setValue(ResourceState.success("CSV_EXPORTED", "CSV exportado: " + csv.getName()));
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        backgroundTaskState.setValue(ResourceState.error("Error al exportar CSV: " + e.getMessage())));
            }
        });
    }
}
