package com.cuentasclaras.app.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;

import com.cuentasclaras.app.data.local.DatabaseHelper;
import com.cuentasclaras.app.data.local.SavingsLocalDao;
import com.cuentasclaras.app.data.local.model.SavingsEntry;
import com.cuentasclaras.app.util.AppExecutors;

import java.util.List;

/**
 * Repositorio para gestionar aportes y retiros de emergencia de la Bóveda de Ahorros en SQLite.
 */
public class SavingsRepository {

    public interface Callback<T> {
        void onSuccess(T data);

        void onError(String message);
    }

    private final SavingsLocalDao dao;
    private final AppExecutors executors;

    public SavingsRepository(@NonNull Context context) {
        this.dao = new SavingsLocalDao(DatabaseHelper.getInstance(context));
        this.executors = AppExecutors.getInstance();
    }

    public void loadAll(@NonNull String userId, @NonNull Callback<List<SavingsEntry>> callback) {
        executors.diskIO().execute(() -> {
            try {
                List<SavingsEntry> list = dao.getAllByUser(userId);
                executors.mainThread().execute(() -> callback.onSuccess(list));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("Error al cargar tu bóveda de ahorros: " + e.getMessage()));
            }
        });
    }

    public void insert(@NonNull SavingsEntry entry, @NonNull Callback<Long> callback) {
        executors.diskIO().execute(() -> {
            try {
                long newId = dao.insert(entry);
                entry.setId(newId);
                executors.mainThread().execute(() -> callback.onSuccess(newId));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo registrar el movimiento de ahorro: " + e.getMessage()));
            }
        });
    }

    public void delete(long entryId, @NonNull String userId, @NonNull Callback<Integer> callback) {
        executors.diskIO().execute(() -> {
            try {
                int rows = dao.delete(entryId, userId);
                executors.mainThread().execute(() -> callback.onSuccess(rows));
            } catch (Exception e) {
                executors.mainThread().execute(() ->
                        callback.onError("No se pudo eliminar el registro: " + e.getMessage()));
            }
        });
    }
}
