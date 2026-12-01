package com.cuentasclaras.app.util;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Administrador centralizado de hilos de ejecución (Threads / ExecutorService).
 * Permite ejecutar operaciones de base de datos local (SQLite), cálculos pesados
 * y exportación de archivos CSV en segundo plano sin bloquear el hilo principal (UI).
 */
public final class AppExecutors {

    private static volatile AppExecutors instance;

    private final ExecutorService diskIO;
    private final ExecutorService backgroundPool;
    private final Executor mainThread;

    private AppExecutors() {
        // Hilo único secuencial para escritura segura en SQLite
        this.diskIO = Executors.newSingleThreadExecutor();
        // Pool de 2 hilos para procesamiento paralelo (resumen mensual, exportación CSV, bitmaps)
        this.backgroundPool = Executors.newFixedThreadPool(2);
        // Ejecutor que publica resultados de vuelta al hilo principal de Android
        this.mainThread = new MainThreadExecutor();
    }

    /**
     * Obtiene la instancia única (Singleton thread-safe).
     */
    public static AppExecutors getInstance() {
        if (instance == null) {
            synchronized (AppExecutors.class) {
                if (instance == null) {
                    instance = new AppExecutors();
                }
            }
        }
        return instance;
    }

    public ExecutorService diskIO() {
        return diskIO;
    }

    public ExecutorService background() {
        return backgroundPool;
    }

    public Executor mainThread() {
        return mainThread;
    }

    private static class MainThreadExecutor implements Executor {
        private final Handler mainThreadHandler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(@NonNull Runnable command) {
            mainThreadHandler.post(command);
        }
    }
}
