package com.cuentasclaras.app.ui.transactions;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.repository.TransactionRepository;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.InputValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para el módulo de Movimientos (CRUD SQLite de gastos e ingresos).
 */
public class TransactionsViewModel extends AndroidViewModel {

    private final TransactionRepository repository;
    private final MutableLiveData<List<Transaction>> transactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<ResourceState<String>> actionState = new MutableLiveData<>(ResourceState.idle());

    public TransactionsViewModel(@NonNull Application application) {
        super(application);
        this.repository = new TransactionRepository(application);
    }

    public LiveData<List<Transaction>> getTransactions() {
        return transactions;
    }

    public LiveData<ResourceState<String>> getActionState() {
        return actionState;
    }

    public void loadTransactions(@NonNull String userId) {
        actionState.setValue(ResourceState.loading());
        repository.loadAll(userId, new TransactionRepository.DataCallback<List<Transaction>>() {
            @Override
            public void onSuccess(List<Transaction> data) {
                transactions.setValue(data);
                actionState.setValue(ResourceState.idle());
            }

            @Override
            public void onError(String message) {
                actionState.setValue(ResourceState.error(message));
            }
        });
    }

    /**
     * Valida y guarda (crea o actualiza) un movimiento financiero en SQLite.
     */
    public void saveTransaction(long editingId,
                                @NonNull String userId,
                                @NonNull String type,
                                String rawAmount,
                                @NonNull String category,
                                String description,
                                boolean recurring,
                                float rating,
                                double latitude,
                                double longitude,
                                boolean hasLocation,
                                long existingDateMillis) {
        double amount = InputValidator.parsePositiveAmount(rawAmount);
        if (amount <= 0) {
            actionState.setValue(ResourceState.error("Ingresa un monto numérico válido mayor a 0."));
            return;
        }
        if (!InputValidator.isNotBlank(description)) {
            actionState.setValue(ResourceState.error("La descripción del movimiento es obligatoria."));
            return;
        }

        // Control básico de duplicados exactos en menos de 60 segundos al crear
        if (editingId <= 0) {
            List<Transaction> current = transactions.getValue();
            if (current != null) {
                String normDesc = InputValidator.normalizeForComparison(description);
                long now = System.currentTimeMillis();
                for (Transaction item : current) {
                    boolean sameDesc = InputValidator.normalizeForComparison(item.getDescription()).equals(normDesc);
                    boolean sameAmount = Math.abs(item.getAmount() - amount) < 0.01;
                    boolean sameCategory = item.getCategory().equals(category);
                    boolean recent = Math.abs(now - item.getDateMillis()) < 60_000L;
                    if (sameDesc && sameAmount && sameCategory && recent) {
                        actionState.setValue(ResourceState.error(
                                "Ya registraste este mismo movimiento hace unos segundos."));
                        return;
                    }
                }
            }
        }

        long dateMillis = (editingId > 0 && existingDateMillis > 0)
                ? existingDateMillis
                : System.currentTimeMillis();

        Transaction tx = new Transaction(
                editingId,
                userId,
                type,
                amount,
                category,
                description.trim(),
                dateMillis,
                recurring,
                rating,
                latitude,
                longitude,
                hasLocation
        );

        actionState.setValue(ResourceState.loading());
        if (editingId > 0) {
            repository.update(tx, new TransactionRepository.DataCallback<Integer>() {
                @Override
                public void onSuccess(Integer rows) {
                    actionState.setValue(ResourceState.success("UPDATED", "Movimiento actualizado en SQLite."));
                    loadTransactions(userId);
                }

                @Override
                public void onError(String message) {
                    actionState.setValue(ResourceState.error(message));
                }
            });
        } else {
            repository.insert(tx, new TransactionRepository.DataCallback<Long>() {
                @Override
                public void onSuccess(Long newId) {
                    actionState.setValue(ResourceState.success("CREATED", "Movimiento guardado en SQLite."));
                    loadTransactions(userId);
                }

                @Override
                public void onError(String message) {
                    actionState.setValue(ResourceState.error(message));
                }
            });
        }
    }

    public void deleteTransaction(long transactionId, @NonNull String userId) {
        actionState.setValue(ResourceState.loading());
        repository.delete(transactionId, userId, new TransactionRepository.DataCallback<Integer>() {
            @Override
            public void onSuccess(Integer rows) {
                actionState.setValue(ResourceState.success("DELETED", "Movimiento eliminado."));
                loadTransactions(userId);
            }

            @Override
            public void onError(String message) {
                actionState.setValue(ResourceState.error(message));
            }
        });
    }
}
