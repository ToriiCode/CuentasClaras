package com.cuentasclaras.app.data.remote;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

/**
 * Fuente de datos remota que encapsula Firebase Authentication.
 * Traduce las excepciones técnicas a mensajes claros en español y protege las llamadas con try/catch.
 */
public class AuthDataSource {

    public interface AuthCallback {
        void onSuccess(@NonNull FirebaseUser user);

        void onError(@NonNull String errorMessage);
    }

    private final FirebaseAuth firebaseAuth;

    public AuthDataSource() {
        this.firebaseAuth = FirebaseAuth.getInstance();
    }

    @Nullable
    public FirebaseUser getCurrentUser() {
        return firebaseAuth.getCurrentUser();
    }

    /**
     * Inicia sesión con correo y contraseña en Firebase Authentication.
     */
    public void login(@NonNull String email, @NonNull String password, @NonNull AuthCallback callback) {
        try {
            firebaseAuth.signInWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener(authResult -> {
                        FirebaseUser user = authResult.getUser();
                        if (user != null) {
                            callback.onSuccess(user);
                        } else {
                            callback.onError("No se pudo recuperar la sesión del usuario.");
                        }
                    })
                    .addOnFailureListener(e -> callback.onError(mapFirebaseError(e)));
        } catch (Exception e) {
            callback.onError("Error inesperado al iniciar sesión: " + e.getMessage());
        }
    }

    /**
     * Registra un usuario nuevo y asigna su nombre visible en Firebase Authentication.
     */
    public void register(@NonNull String fullName,
                         @NonNull String email,
                         @NonNull String password,
                         @NonNull AuthCallback callback) {
        try {
            firebaseAuth.createUserWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener(authResult -> {
                        FirebaseUser user = authResult.getUser();
                        if (user == null) {
                            callback.onError("Cuenta creada, pero no se pudo iniciar sesión.");
                            return;
                        }
                        UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                                .setDisplayName(fullName.trim())
                                .build();
                        user.updateProfile(profileUpdate)
                                .addOnCompleteListener(task -> callback.onSuccess(user));
                    })
                    .addOnFailureListener(e -> callback.onError(mapFirebaseError(e)));
        } catch (Exception e) {
            callback.onError("Error inesperado al registrar la cuenta: " + e.getMessage());
        }
    }

    /**
     * Cierra la sesión activa en Firebase Authentication.
     */
    public void logout() {
        try {
            firebaseAuth.signOut();
        } catch (Exception ignored) {
            // Evita fallos si Firebase no fue inicializado en entornos de prueba
        }
    }

    /**
     * Mapea excepciones de Firebase Auth a mensajes comprensibles para el usuario final.
     */
    private String mapFirebaseError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Sin conexión a Internet. Verifica tu red e intenta nuevamente.";
        }
        if (exception instanceof FirebaseAuthInvalidUserException) {
            return "No existe una cuenta registrada con ese correo electrónico.";
        }
        if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            return "Correo o contraseña incorrectos. Revisa tus credenciales.";
        }
        if (exception instanceof FirebaseAuthUserCollisionException) {
            return "Ya existe una cuenta registrada con ese correo electrónico.";
        }
        if (exception instanceof FirebaseAuthWeakPasswordException) {
            return "La contraseña es demasiado débil. Usa al menos 6 caracteres.";
        }
        String raw = exception != null ? exception.getMessage() : null;
        if (raw != null && raw.contains("API key")) {
            return "Configura tu archivo app/google-services.json desde Firebase Console para autenticar.";
        }
        return raw != null ? "Error de autenticación: " + raw : "Error desconocido de autenticación.";
    }
}
