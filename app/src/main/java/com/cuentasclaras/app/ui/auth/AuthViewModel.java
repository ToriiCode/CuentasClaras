package com.cuentasclaras.app.ui.auth;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.cuentasclaras.app.data.remote.AuthDataSource;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.InputValidator;
import com.google.firebase.auth.FirebaseUser;

/**
 * ViewModel para LoginActivity (patrón MVVM).
 * Valida los datos ingresados y coordina el inicio de sesión o registro con FirebaseAuth.
 */
public class AuthViewModel extends ViewModel {

    private final AuthRepository authRepository;
    private final MutableLiveData<ResourceState<FirebaseUser>> authState =
            new MutableLiveData<>(ResourceState.idle());

    public AuthViewModel() {
        this.authRepository = new AuthRepository();
    }

    public LiveData<ResourceState<FirebaseUser>> getAuthState() {
        return authState;
    }

    /**
     * Valida las credenciales y ejecuta el inicio de sesión.
     */
    public void login(String email, String password) {
        if (!InputValidator.isValidEmail(email)) {
            authState.setValue(ResourceState.error("Ingresa un correo electrónico con formato válido."));
            return;
        }
        if (!InputValidator.isValidPassword(password)) {
            authState.setValue(ResourceState.error("La contraseña debe tener al menos 6 caracteres."));
            return;
        }

        authState.setValue(ResourceState.loading());
        authRepository.login(email, password, new AuthDataSource.AuthCallback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user) {
                authState.postValue(ResourceState.success(user, "Sesión iniciada correctamente."));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                authState.postValue(ResourceState.error(errorMessage));
            }
        });
    }

    /**
     * Valida todos los campos del registro y crea un nuevo usuario en Firebase.
     */
    public void register(String fullName, String email, String password, String confirmPassword) {
        if (!InputValidator.isNotBlank(fullName)) {
            authState.setValue(ResourceState.error("Ingresa tu nombre completo."));
            return;
        }
        if (!InputValidator.isValidEmail(email)) {
            authState.setValue(ResourceState.error("Ingresa un correo electrónico con formato válido."));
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
        authRepository.register(fullName, email, password, new AuthDataSource.AuthCallback() {
            @Override
            public void onSuccess(@NonNull FirebaseUser user) {
                authState.postValue(ResourceState.success(user, "Cuenta creada con éxito."));
            }

            @Override
            public void onError(@NonNull String errorMessage) {
                authState.postValue(ResourceState.error(errorMessage));
            }
        });
    }
}
