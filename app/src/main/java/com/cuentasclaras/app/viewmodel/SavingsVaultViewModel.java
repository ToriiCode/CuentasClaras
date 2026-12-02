package com.cuentasclaras.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.AppExecutors;
import com.cuentasclaras.app.data.DatabaseHelper;
import com.cuentasclaras.app.model.SavingsEntry;
import com.cuentasclaras.app.util.FinanceUtils;
import com.cuentasclaras.app.util.InputValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para la Bóveda de Ahorros (SavingsVaultActivity).
 */
public class SavingsVaultViewModel extends AndroidViewModel {

    private final DatabaseHelper db;
    private final AppExecutors executors;

    private final MutableLiveData<List<SavingsEntry>> entries = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<FinanceUtils.SavingsStats> stats = new MutableLiveData<>();
    private final MutableLiveData<ResourceState<String>> status = new MutableLiveData<>(ResourceState.idle());

    public SavingsVaultViewModel(@NonNull Application application) {
        super(application);
        this.db = DatabaseHelper.getInstance(application);
        this.executors = AppExecutors.getInstance();
    }

    public LiveData<List<SavingsEntry>> getEntries() { return entries; }
    public LiveData<FinanceUtils.SavingsStats> getStats() { return stats; }
    public LiveData<ResourceState<String>> getStatus() { return status; }

    public double getCurrentVaultBalance() {
        return stats.getValue() != null ? stats.getValue().getTotalVaultBalance() : 0.0;
    }

    public void loadEntries(@NonNull String userId) {
        status.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                List<SavingsEntry> data = db.getSavingsByUser(userId);
                FinanceUtils.SavingsStats calc = FinanceUtils.calculateSavingsStats(data, System.currentTimeMillis());
                executors.mainThread().execute(() -> {
                    entries.setValue(data);
                    stats.setValue(calc);
                    status.setValue(ResourceState.idle());
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        status.setValue(ResourceState.error("Error cargando ahorros: " + e.getMessage())));
            }
        });
    }

    public void addDeposit(@NonNull String userId, String rawAmount, String note) {
        double amount = InputValidator.parsePositiveAmount(rawAmount);
        if (amount <= 0) {
            status.setValue(ResourceState.error("Ingresa un monto de ahorro mayor a 0."));
            return;
        }
        String safeNote = InputValidator.isNotBlank(note) ? note.trim() : "Aporte de ahorro";
        SavingsEntry entry = new SavingsEntry(0L, userId, SavingsEntry.TYPE_DEPOSIT,
                amount, safeNote, System.currentTimeMillis());
        saveEntry(userId, entry, "¡Ahorro agregado a tu bóveda!");
    }

    public void withdrawEmergency(@NonNull String userId, String rawAmount, String note) {
        double amount = InputValidator.parsePositiveAmount(rawAmount);
        if (amount <= 0) {
            status.setValue(ResourceState.error("Ingresa un monto válido mayor a 0."));
            return;
        }
        if (amount > getCurrentVaultBalance()) {
            status.setValue(ResourceState.error("Saldo insuficiente en tu bóveda de ahorros."));
            return;
        }
        if (!InputValidator.isNotBlank(note)) {
            status.setValue(ResourceState.error("Indica el motivo de la emergencia."));
            return;
        }
        SavingsEntry entry = new SavingsEntry(0L, userId, SavingsEntry.TYPE_EMERGENCY_WITHDRAW,
                amount, note.trim(), System.currentTimeMillis());
        saveEntry(userId, entry, "Retiro de emergencia registrado.");
    }

    private void saveEntry(@NonNull String userId, SavingsEntry entry, String successMsg) {
        status.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                db.insertSavingsEntry(entry);
                executors.mainThread().execute(() -> {
                    status.setValue(ResourceState.success("SAVED", successMsg));
                    loadEntries(userId);
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        status.setValue(ResourceState.error("Error al guardar ahorro: " + e.getMessage())));
            }
        });
    }

    public void deleteEntry(long entryId, @NonNull String userId) {
        status.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                db.deleteSavingsEntry(entryId, userId);
                executors.mainThread().execute(() -> {
                    status.setValue(ResourceState.success("DELETED", "Registro eliminado de tu bóveda."));
                    loadEntries(userId);
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        status.setValue(ResourceState.error("Error al eliminar: " + e.getMessage())));
            }
        });
    }
}
