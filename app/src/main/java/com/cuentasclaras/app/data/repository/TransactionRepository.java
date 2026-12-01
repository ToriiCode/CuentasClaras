package com.cuentasclaras.app.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;

import com.cuentasclaras.app.data.local.DatabaseHelper;
import com.cuentasclaras.app.data.local.TransactionLocalDao;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.util.AppExecutors;

import java.util.List;

/**
 * Repositorio para gestionar el CRUD offline de gastos e ingresos en SQLite.
 * Ejecuta todas las consultas en un ExecutorService (diskIO) para no bloquear el hilo UI.
 */
public class TransactionRepository {

    public interface DataCallback<T> {
        void onSuccess(T data);

        void onError(String message);
    }

    private final TransactionLocalDao dao;
    private final AppExecutors executors;

    public TransactionRepository(@NonNull Context context) {
        this.dao = new TransactionLocalDao(DatabaseHelper.getInstance(context));
        this.executors = AppExecutors.getInstance();
    }

    public void loadAll(@NonNull String userId, @NonNull DataCallback<List<Transaction>> callback) {
        executors.diskIO().execute(() -> {
            try {
                List<Transaction> list = dao.getAllByUser(userId);
                executors.mainThread().execute(() -> callback.onSuccess(list));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("Error al leer movimientos locales: " + e.getMessage()));
            }
        });
    }

    public void loadWithLocation(@NonNull String userId, @NonNull DataCallback<List<Transaction>> callback) {
        executors.diskIO().execute(() -> {
            try {
                List<Transaction> list = dao.getWithLocationByUser(userId);
                executors.mainThread().execute(() -> callback.onSuccess(list));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("Error al cargar gastos geolocalizados: " + e.getMessage()));
            }
        });
    }

    public void insert(@NonNull Transaction transaction, @NonNull DataCallback<Long> callback) {
        executors.diskIO().execute(() -> {
            try {
                long newId = dao.insert(transaction);
                transaction.setId(newId);
                executors.mainThread().execute(() -> callback.onSuccess(newId));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo guardar el movimiento: " + e.getMessage()));
            }
        });
    }

    public void update(@NonNull Transaction transaction, @NonNull DataCallback<Integer> callback) {
        executors.diskIO().execute(() -> {
            try {
                int rows = dao.update(transaction);
                executors.mainThread().execute(() -> callback.onSuccess(rows));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo actualizar el movimiento: " + e.getMessage()));
            }
        });
    }

    public void delete(long transactionId, @NonNull String userId, @NonNull DataCallback<Integer> callback) {
        executors.diskIO().execute(() -> {
            try {
                int rows = dao.delete(transactionId, userId);
                executors.mainThread().execute(() -> callback.onSuccess(rows));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo eliminar el movimiento: " + e.getMessage()));
            }
        });
    }
}
