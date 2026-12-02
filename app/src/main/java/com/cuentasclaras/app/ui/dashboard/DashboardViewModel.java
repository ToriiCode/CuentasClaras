package com.cuentasclaras.app.ui.dashboard;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.local.model.SavingsEntry;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.local.model.UserProfile;
import com.cuentasclaras.app.data.remote.FirestoreDataSource;
import com.cuentasclaras.app.data.remote.model.Budget;
import com.cuentasclaras.app.data.repository.CloudFinanceRepository;
import com.cuentasclaras.app.data.repository.ProfileRepository;
import com.cuentasclaras.app.data.repository.SavingsRepository;
import com.cuentasclaras.app.data.repository.TransactionRepository;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.AppExecutors;
import com.cuentasclaras.app.util.CsvExporter;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.MonthlySummaryCalculator;
import com.cuentasclaras.app.util.SavingsStatsCalculator;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel del Dashboard principal (MVVM).
 * Integra perfil local, movimientos SQLite, presupuestos Firestore y procesamiento asíncrono
 * con ExecutorService (resumen mensual y exportación CSV sin bloquear la UI).
 */
public class DashboardViewModel extends AndroidViewModel {

    private final TransactionRepository transactionRepository;
    private final ProfileRepository profileRepository;
    private final SavingsRepository savingsRepository;
    private final CloudFinanceRepository cloudRepository;
    private final AppExecutors executors;

    private final MutableLiveData<UserProfile> userProfile = new MutableLiveData<>();
    private final MutableLiveData<List<Transaction>> transactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<MonthlySummaryCalculator.MonthlySummary> monthlySummary =
            new MutableLiveData<>();
    private final MutableLiveData<SavingsStatsCalculator.SavingsStats> savingsStats =
            new MutableLiveData<>();
    private final MutableLiveData<Double> monthlyBudgetLimit = new MutableLiveData<>(0.0);
    private final MutableLiveData<ResourceState<String>> backgroundTaskState =
            new MutableLiveData<>(ResourceState.idle());
    private final MutableLiveData<File> exportedCsvFile = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        this.transactionRepository = new TransactionRepository(application);
        this.profileRepository = new ProfileRepository(application);
        this.savingsRepository = new SavingsRepository(application);
        this.cloudRepository = new CloudFinanceRepository();
        this.executors = AppExecutors.getInstance();
    }

    public LiveData<UserProfile> getUserProfile() {
        return userProfile;
    }

    public LiveData<List<Transaction>> getTransactions() {
        return transactions;
    }

    public LiveData<MonthlySummaryCalculator.MonthlySummary> getMonthlySummary() {
        return monthlySummary;
    }

    public LiveData<SavingsStatsCalculator.SavingsStats> getSavingsStats() {
        return savingsStats;
    }

    public LiveData<Double> getMonthlyBudgetLimit() {
        return monthlyBudgetLimit;
    }

    public LiveData<ResourceState<String>> getBackgroundTaskState() {
        return backgroundTaskState;
    }

    public LiveData<File> getExportedCsvFile() {
        return exportedCsvFile;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public void loadDashboardData(@NonNull String userId,
                                  @Nullable String fallbackName,
                                  @Nullable String email) {
        profileRepository.loadOrCreateProfile(userId, fallbackName, email,
                new ProfileRepository.ProfileCallback() {
                    @Override
                    public void onSuccess(@NonNull UserProfile profile) {
                        userProfile.setValue(profile);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        errorMessage.setValue(message);
                    }
                });

        transactionRepository.loadAll(userId, new TransactionRepository.DataCallback<List<Transaction>>() {
            @Override
            public void onSuccess(List<Transaction> list) {
                transactions.setValue(list);
                computeSummaryAsync(list, false);
            }

            @Override
            public void onError(String message) {
                errorMessage.setValue(message);
            }
        });

        savingsRepository.loadAll(userId, new SavingsRepository.Callback<List<SavingsEntry>>() {
            @Override
            public void onSuccess(List<SavingsEntry> data) {
                savingsStats.setValue(SavingsStatsCalculator.calculate(data, System.currentTimeMillis()));
            }

            @Override
            public void onError(String message) {
                // Mantiene UI operativa si hay error de lectura
            }
        });

        String currentMonth = CurrencyFormatter.getCurrentMonthKey();
        cloudRepository.loadBudgets(userId, new FirestoreDataSource.FirestoreCallback<List<Budget>>() {
            @Override
            public void onSuccess(List<Budget> budgets) {
                double monthTotal = 0.0;
                for (Budget b : budgets) {
                    if (currentMonth.equals(b.getMonth())) {
                        monthTotal += b.getLimitAmount();
                    }
                }
                monthlyBudgetLimit.setValue(monthTotal);
            }

            @Override
            public void onError(String message) {
                // Mantiene operación local offline si Firestore no está disponible
            }
        });
    }

    /**
     * Lanza el cálculo del resumen mensual explícitamente en segundo plano con ProgressBar visible.
     */
    public void recalculateSummaryInBackground() {
        List<Transaction> current = transactions.getValue();
        computeSummaryAsync(current != null ? current : new ArrayList<>(), true);
    }

    private void computeSummaryAsync(List<Transaction> sourceList, boolean notifyUser) {
        final List<Transaction> snapshot = new ArrayList<>(sourceList);
        if (notifyUser) {
            backgroundTaskState.setValue(ResourceState.loading());
        }
        executors.background().execute(() -> {
            try {
                MonthlySummaryCalculator.MonthlySummary summary =
                        MonthlySummaryCalculator.calculate(snapshot);
                executors.mainThread().execute(() -> {
                    monthlySummary.setValue(summary);
                    if (notifyUser) {
                        backgroundTaskState.setValue(ResourceState.success(
                                "SUMMARY_DONE",
                                "Resumen mensual recalculado en segundo plano ("
                                        + summary.getTransactionCount() + " movimientos)."));
                    }
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        backgroundTaskState.setValue(ResourceState.error(
                                "Error al calcular resumen: " + e.getMessage())));
            }
        });
    }

    /**
     * Exporta todos los movimientos locales a un archivo CSV en segundo plano usando ExecutorService.
     */
    public void exportCsvInBackground() {
        List<Transaction> current = transactions.getValue();
        if (current == null || current.isEmpty()) {
            backgroundTaskState.setValue(ResourceState.error(
                    "No hay movimientos registrados para exportar a CSV."));
            return;
        }
        final List<Transaction> snapshot = new ArrayList<>(current);
        backgroundTaskState.setValue(ResourceState.loading());

        executors.background().execute(() -> {
            try {
                File csv = CsvExporter.exportTransactionsToCsv(getApplication(), snapshot);
                executors.mainThread().execute(() -> {
                    exportedCsvFile.setValue(csv);
                    backgroundTaskState.setValue(ResourceState.success(
                            "CSV_EXPORTED",
                            "CSV exportado: " + csv.getName()));
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        backgroundTaskState.setValue(ResourceState.error(
                                "Error al exportar CSV: " + e.getMessage())));
            }
        });
    }
}
