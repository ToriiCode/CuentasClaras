package com.cuentasclaras.app.ui.common;

import androidx.annotation.Nullable;

/**
 * Contenedor genérico de estado para comunicar resultados asíncronos desde los ViewModels a la UI.
 *
 * @param <T> Tipo de dato devuelto en caso de éxito.
 */
public class ResourceState<T> {

    public enum Status {
        IDLE,
        LOADING,
        SUCCESS,
        ERROR
    }

    private final Status status;
    @Nullable
    private final T data;
    @Nullable
    private final String message;

    private ResourceState(Status status, @Nullable T data, @Nullable String message) {
        this.status = status;
        this.data = data;
        this.message = message;
    }

    public static <T> ResourceState<T> idle() {
        return new ResourceState<>(Status.IDLE, null, null);
    }

    public static <T> ResourceState<T> loading() {
        return new ResourceState<>(Status.LOADING, null, null);
    }

    public static <T> ResourceState<T> success(@Nullable T data) {
        return new ResourceState<>(Status.SUCCESS, data, null);
    }

    public static <T> ResourceState<T> success(@Nullable T data, @Nullable String message) {
        return new ResourceState<>(Status.SUCCESS, data, message);
    }

    public static <T> ResourceState<T> error(String message) {
        return new ResourceState<>(Status.ERROR, null, message);
    }

    public Status getStatus() {
        return status;
    }

    @Nullable
    public T getData() {
        return data;
    }

    @Nullable
    public String getMessage() {
        return message;
    }
}
