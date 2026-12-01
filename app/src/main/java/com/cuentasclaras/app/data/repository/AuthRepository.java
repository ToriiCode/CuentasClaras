package com.cuentasclaras.app.data.repository;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.cuentasclaras.app.data.remote.AuthDataSource;
import com.google.firebase.auth.FirebaseUser;

/**
 * Repositorio de autenticación que expone las operaciones de sesión a los ViewModels (MVVM).
 */
public class AuthRepository {

    private final AuthDataSource authDataSource;

    public AuthRepository() {
        this.authDataSource = new AuthDataSource();
    }

    @Nullable
    public FirebaseUser getCurrentUser() {
        return authDataSource.getCurrentUser();
    }

    public boolean hasActiveSession() {
        return authDataSource.getCurrentUser() != null;
    }

    public void login(@NonNull String email, @NonNull String password,
                      @NonNull AuthDataSource.AuthCallback callback) {
        authDataSource.login(email, password, callback);
    }

    public void register(@NonNull String fullName, @NonNull String email, @NonNull String password,
                         @NonNull AuthDataSource.AuthCallback callback) {
        authDataSource.register(fullName, email, password, callback);
    }

    public void logout() {
        authDataSource.logout();
    }
}
