package com.cuentasclaras.app.ui.savings;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.local.model.SavingsEntry;
import com.cuentasclaras.app.data.repository.SavingsRepository;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.SavingsStatsCalculator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para SavingsVaultActivity (MVVM).
 * Gestiona depósitos de ahorro, retiros de emergencia (verificando saldo suficiente)
 * y cálculo del porcentaje de mejora mensual frente al mes anterior.
 */
public class SavingsVaultViewModel extends AndroidViewModel {

    private final SavingsRepository repository;
    private final MutableLiveData<List<SavingsEntry>> entries = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<SavingsStatsCalculator.SavingsStats> stats = new MutableLiveData<>();
    private final MutableLiveData<ResourceState<String>> status = new MutableLiveData<>(ResourceState.idle());

    public SavingsVaultViewModel(@NonNull Application application) {
        super(application);
        this.repository = new SavingsRepository(application);
    }

    public LiveData<List<SavingsEntry>> getEntries() {
        return entries;
    }

    public LiveData<SavingsStatsCalculator.SavingsStats> getStats() {
        return stats;
    }

    public LiveData<ResourceState<String>> getStatus() {
        return status;
    }

    public double getCurrentVaultBalance() {
        SavingsStatsCalculator.SavingsStats current = stats.getValue();
        return current != null ? current.getTotalVaultBalance() : 0.0;
    }

    public void loadEntries(@NonNull String userId) {
        status.setValue(ResourceState.loading());
        repository.loadAll(userId, new SavingsRepository.Callback<List<SavingsEntry>>() {
            @Override
            public void onSuccess(List<SavingsEntry> data) {
                entries.setValue(data);
                stats.setValue(SavingsStatsCalculator.calculate(data, System.currentTimeMillis()));
                status.setValue(ResourceState.idle());
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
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
        SavingsEntry entry = new SavingsEntry(
                0L, userId, SavingsEntry.TYPE_DEPOSIT, amount, safeNote, System.currentTimeMillis());

        status.setValue(ResourceState.loading());
        repository.insert(entry, new SavingsRepository.Callback<Long>() {
            @Override
            public void onSuccess(Long id) {
                status.setValue(ResourceState.success("SAVED", "¡Ahorro agregado a tu bóveda!"));
                loadEntries(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    public void withdrawEmergency(@NonNull String userId, String rawAmount, String note) {
        double amount = InputValidator.parsePositiveAmount(rawAmount);
        if (amount <= 0) {
            status.setValue(ResourceState.error("Ingresa un monto válido mayor a 0 para retirar."));
            return;
        }
        double available = getCurrentVaultBalance();
        if (amount > available) {
            status.setValue(ResourceState.error(
                    "Saldo insuficiente en tu bóveda de ahorros para ese retiro."));
            return;
        }
        if (!InputValidator.isNotBlank(note)) {
            status.setValue(ResourceState.error("Indica el motivo de la emergencia para registrar el retiro."));
            return;
        }

        SavingsEntry entry = new SavingsEntry(
                0L, userId, SavingsEntry.TYPE_EMERGENCY_WITHDRAW, amount,
                note.trim(), System.currentTimeMillis());

        status.setValue(ResourceState.loading());
        repository.insert(entry, new SavingsRepository.Callback<Long>() {
            @Override
            public void onSuccess(Long id) {
                status.setValue(ResourceState.success("SAVED", "Retiro de emergencia registrado."));
                loadEntries(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    public void deleteEntry(long entryId, @NonNull String userId) {
        status.setValue(ResourceState.loading());
        repository.delete(entryId, userId, new SavingsRepository.Callback<Integer>() {
            @Override
            public void onSuccess(Integer rows) {
                status.setValue(ResourceState.success("DELETED", "Registro eliminado de tu bóveda."));
                loadEntries(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }
}
