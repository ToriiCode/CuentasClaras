package com.cuentasclaras.app.util;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

/**
 * Helper para obtener coordenadas GPS (latitud y longitud) mediante FusedLocationProviderClient,
 * verificando permisos en tiempo de ejecución y manejando errores con respaldo a última ubicación.
 */
public class LocationHelper {

    public interface LocationCallback {
        void onLocationResult(double latitude, double longitude);

        void onLocationError(@NonNull String errorMessage);
    }

    private final Context appContext;
    private final FusedLocationProviderClient fusedLocationClient;

    public LocationHelper(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext);
    }

    public static boolean hasLocationPermission(@NonNull Context context) {
        boolean fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        return fine || coarse;
    }

    /**
     * Obtiene la ubicación actual del dispositivo o, en su defecto, la última ubicación conocida.
     */
    @SuppressLint("MissingPermission")
    public void fetchCurrentLocation(@NonNull LocationCallback callback) {
        if (!hasLocationPermission(appContext)) {
            callback.onLocationError("Permiso de ubicación no concedido.");
            return;
        }
        try {
            CancellationTokenSource tokenSource = new CancellationTokenSource();
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.getToken())
                    .addOnSuccessListener(location -> {
                        if (location != null) {
                            callback.onLocationResult(location.getLatitude(), location.getLongitude());
                        } else {
                            fallbackToLastLocation(callback);
                        }
                    })
                    .addOnFailureListener(e -> fallbackToLastLocation(callback));
        } catch (SecurityException se) {
            callback.onLocationError("Sin permisos suficientes para acceder al GPS.");
        } catch (Exception e) {
            callback.onLocationError("Error al solicitar ubicación GPS: " + e.getMessage());
        }
    }

    @SuppressLint("MissingPermission")
    private void fallbackToLastLocation(@NonNull LocationCallback callback) {
        if (!hasLocationPermission(appContext)) {
            callback.onLocationError("Permiso de ubicación no concedido.");
            return;
        }
        try {
            fusedLocationClient.getLastLocation()
                    .addOnSuccessListener((Location location) -> {
                        if (location != null) {
                            callback.onLocationResult(location.getLatitude(), location.getLongitude());
                        } else {
                            callback.onLocationError(
                                    "No se pudo obtener señal GPS. Activa la ubicación en el dispositivo.");
                        }
                    })
                    .addOnFailureListener(e ->
                            callback.onLocationError("No fue posible recuperar la ubicación: " + e.getMessage()));
        } catch (Exception e) {
            callback.onLocationError("Error obteniendo última ubicación: " + e.getMessage());
        }
    }
}
