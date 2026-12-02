package com.cuentasclaras.app.viewmodel;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.cuentasclaras.app.data.FirebaseManager;
import com.cuentasclaras.app.util.InputValidator;
import com.google.firebase.auth.FirebaseUser;

/**
 * ViewModel de autenticación (LoginActivity).
 */
public class AuthViewModel extends ViewModel {

    private final FirebaseManager firebase = new FirebaseManager();
    private final MutableLiveData<ResourceState<FirebaseUser>> authState =
            new MutableLiveData<>(ResourceState.idle());

    public LiveData<ResourceState<FirebaseUser>> getAuthState() {
        return authState;
    }

    public void login(String email, String password) {
        if (!InputValidator.isValidEmail(email)) {
            authState.setValue(ResourceState.error("Ingresa un correo electrónico válido."));
            return;
        }
        if (!InputValidator.isValidPassword(password)) {
            authState.setValue(ResourceState.error("La contraseña debe tener al menos 6 caracteres."));
            return;
        }
        authState.setValue(ResourceState.loading());
        firebase.login(email, password, new FirebaseManager.Callback<FirebaseUser>() {
            @Override public void onSuccess(FirebaseUser user) {
                authState.postValue(ResourceState.success(user, "Sesión iniciada correctamente."));
            }
            @Override public void onError(@NonNull String message) {
                authState.postValue(ResourceState.error(message));
            }
        });
    }

    public void register(String fullName, String email, String password, String confirmPassword) {
        if (!InputValidator.isNotBlank(fullName)) {
            authState.setValue(ResourceState.error("Ingresa tu nombre completo."));
            return;
        }
        if (!InputValidator.isValidEmail(email)) {
            authState.setValue(ResourceState.error("Ingresa un correo electrónico válido."));
            return;
        }
        if (!InputValidator.isValidPassword(password)) {
            authState.setValue(ResourceState.error("La contraseña debe tener al menos 6 caracteres."));
            return;
        }
        if (!InputValidator.passwordsMatch(password, confirmPassword)) {
            authState.setValue(ResourceState.error("Las contraseñas no coinciden."));
            return;
        }
        authState.setValue(ResourceState.loading());
        firebase.register(fullName, email, password, new FirebaseManager.Callback<FirebaseUser>() {
            @Override public void onSuccess(FirebaseUser user) {
                authState.postValue(ResourceState.success(user, "Cuenta creada con éxito."));
            }
            @Override public void onError(@NonNull String message) {
                authState.postValue(ResourceState.error(message));
            }
        });
    }
}
