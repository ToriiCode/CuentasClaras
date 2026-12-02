package com.cuentasclaras.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.cuentasclaras.app.data.AppExecutors;
import com.cuentasclaras.app.data.DatabaseHelper;
import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.util.InputValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para Movimientos SQLite (TransactionsActivity) y Mapa de gastos (ExpenseMapActivity).
 */
public class TransactionsViewModel extends AndroidViewModel {

    private final DatabaseHelper db;
    private final AppExecutors executors;

    private final MutableLiveData<List<Transaction>> transactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<Transaction>> locatedTransactions = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<ResourceState<String>> actionState = new MutableLiveData<>(ResourceState.idle());

    public TransactionsViewModel(@NonNull Application application) {
        super(application);
        this.db = DatabaseHelper.getInstance(application);
        this.executors = AppExecutors.getInstance();
    }

    public LiveData<List<Transaction>> getTransactions() { return transactions; }
    public LiveData<List<Transaction>> getLocatedTransactions() { return locatedTransactions; }
    public LiveData<ResourceState<String>> getActionState() { return actionState; }

    public void loadTransactions(@NonNull String userId) {
        actionState.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                List<Transaction> list = db.getTransactionsByUser(userId);
                executors.mainThread().execute(() -> {
                    transactions.setValue(list);
                    actionState.setValue(ResourceState.idle());
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        actionState.setValue(ResourceState.error("Error leyendo SQLite: " + e.getMessage())));
            }
        });
    }

    public void loadLocatedTransactions(@NonNull String userId) {
        executors.diskIO().execute(() -> {
            try {
                List<Transaction> list = db.getLocatedTransactionsByUser(userId);
                executors.mainThread().execute(() -> locatedTransactions.setValue(list));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        actionState.setValue(ResourceState.error("Error cargando ubicaciones: " + e.getMessage())));
            }
        });
    }

    public void saveTransaction(long editingId, @NonNull String userId, @NonNull String type,
                                String rawAmount, @NonNull String category, String description,
                                boolean recurring, float rating, double lat, double lng,
                                boolean hasLocation, long existingDateMillis) {
        double amount = InputValidator.parsePositiveAmount(rawAmount);
        if (amount <= 0) {
            actionState.setValue(ResourceState.error("Ingresa un monto numérico válido mayor a 0."));
            return;
        }
        if (!InputValidator.isNotBlank(description)) {
            actionState.setValue(ResourceState.error("La descripción del movimiento es obligatoria."));
            return;
        }

        // Prevención de duplicados inmediatos (<60 s)
        if (editingId <= 0 && transactions.getValue() != null) {
            String normDesc = InputValidator.normalizeForComparison(description);
            long now = System.currentTimeMillis();
            for (Transaction item : transactions.getValue()) {
                if (InputValidator.normalizeForComparison(item.getDescription()).equals(normDesc)
                        && Math.abs(item.getAmount() - amount) < 0.01
                        && item.getCategory().equals(category)
                        && Math.abs(now - item.getDateMillis()) < 60_000L) {
                    actionState.setValue(ResourceState.error("Ya registraste este movimiento hace unos segundos."));
                    return;
                }
            }
        }

        long dateMillis = (editingId > 0 && existingDateMillis > 0) ? existingDateMillis : System.currentTimeMillis();
        Transaction tx = new Transaction(editingId, userId, type, amount, category,
                description.trim(), dateMillis, recurring, rating, lat, lng, hasLocation);

        actionState.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                if (editingId > 0) {
                    db.updateTransaction(tx);
                    executors.mainThread().execute(() -> {
                        actionState.setValue(ResourceState.success("UPDATED", "Movimiento actualizado en SQLite."));
                        loadTransactions(userId);
                    });
                } else {
                    db.insertTransaction(tx);
                    executors.mainThread().execute(() -> {
                        actionState.setValue(ResourceState.success("CREATED", "Movimiento guardado en SQLite."));
                        loadTransactions(userId);
                    });
                }
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        actionState.setValue(ResourceState.error("Error al guardar en SQLite: " + e.getMessage())));
            }
        });
    }

    public void deleteTransaction(long transactionId, @NonNull String userId) {
        actionState.setValue(ResourceState.loading());
        executors.diskIO().execute(() -> {
            try {
                db.deleteTransaction(transactionId, userId);
                executors.mainThread().execute(() -> {
                    actionState.setValue(ResourceState.success("DELETED", "Movimiento eliminado."));
                    loadTransactions(userId);
                });
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        actionState.setValue(ResourceState.error("Error al eliminar: " + e.getMessage())));
            }
        });
    }
}
