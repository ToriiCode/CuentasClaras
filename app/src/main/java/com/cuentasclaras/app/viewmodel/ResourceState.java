package com.cuentasclaras.app.viewmodel;

import androidx.annotation.Nullable;

/**
 * Estado genérico para comunicar cargas, éxitos y errores desde los ViewModels a las Views.
 */
public class ResourceState<T> {

    public enum Status { IDLE, LOADING, SUCCESS, ERROR }

    private final Status status;
    @Nullable private final T data;
    @Nullable private final String message;

    private ResourceState(Status status, @Nullable T data, @Nullable String message) {
        this.status = status;
        this.data = data;
        this.message = message;
    }

    public static <T> ResourceState<T> idle() { return new ResourceState<>(Status.IDLE, null, null); }
    public static <T> ResourceState<T> loading() { return new ResourceState<>(Status.LOADING, null, null); }
    public static <T> ResourceState<T> success(@Nullable T data, @Nullable String msg) {
        return new ResourceState<>(Status.SUCCESS, data, msg);
    }
    public static <T> ResourceState<T> error(String msg) { return new ResourceState<>(Status.ERROR, null, msg); }

    public Status getStatus() { return status; }
    @Nullable public T getData() { return data; }
    @Nullable public String getMessage() { return message; }
}
