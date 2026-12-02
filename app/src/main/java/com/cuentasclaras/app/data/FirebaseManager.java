package com.cuentasclaras.app.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.cuentasclaras.app.model.Budget;
import com.cuentasclaras.app.model.SavingsGoal;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

/**
 * Gestor unificado de servicios Firebase:
 * 1) Firebase Authentication (login, registro, sesión activa y cierre de sesión).
 * 2) Cloud Firestore (CRUD de presupuestos mensuales y metas de ahorro por UID).
 */
public class FirebaseManager {

    public interface Callback<T> {
        void onSuccess(T data);

        void onError(@NonNull String message);
    }

    private static final String COLLECTION_USERS = "users";
    private static final String SUB_BUDGETS = "budgets";
    private static final String SUB_GOALS = "savingsGoals";

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;

    public FirebaseManager() {
        this.auth = FirebaseAuth.getInstance();
        this.firestore = FirebaseFirestore.getInstance();
    }

    // ==================== FIREBASE AUTHENTICATION ====================

    @Nullable
    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    public boolean hasActiveSession() {
        return auth.getCurrentUser() != null;
    }

    public void login(@NonNull String email, @NonNull String password,
                      @NonNull Callback<FirebaseUser> callback) {
        try {
            auth.signInWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener(result -> {
                        if (result.getUser() != null) {
                            callback.onSuccess(result.getUser());
                        } else {
                            callback.onError("No se pudo recuperar la sesión del usuario.");
                        }
                    })
                    .addOnFailureListener(e -> callback.onError(mapError(e)));
        } catch (Exception e) {
            callback.onError("Error al iniciar sesión: " + e.getMessage());
        }
    }

    public void register(@NonNull String fullName, @NonNull String email, @NonNull String password,
                         @NonNull Callback<FirebaseUser> callback) {
        try {
            auth.createUserWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener(result -> {
                        FirebaseUser user = result.getUser();
                        if (user == null) {
                            callback.onError("Cuenta creada, pero no se pudo abrir sesión.");
                            return;
                        }
                        UserProfileChangeRequest update = new UserProfileChangeRequest.Builder()
                                .setDisplayName(fullName.trim())
                                .build();
                        user.updateProfile(update).addOnCompleteListener(t -> callback.onSuccess(user));
                    })
                    .addOnFailureListener(e -> callback.onError(mapError(e)));
        } catch (Exception e) {
            callback.onError("Error al registrar cuenta: " + e.getMessage());
        }
    }

    public void logout() {
        try {
            auth.signOut();
        } catch (Exception ignored) {
        }
    }

    // ==================== CLOUD FIRESTORE: PRESUPUESTOS ====================

    private CollectionReference budgetsRef(@NonNull String userId) {
        return firestore.collection(COLLECTION_USERS).document(userId).collection(SUB_BUDGETS);
    }

    private CollectionReference goalsRef(@NonNull String userId) {
        return firestore.collection(COLLECTION_USERS).document(userId).collection(SUB_GOALS);
    }

    public void loadBudgets(@NonNull String userId, @NonNull Callback<List<Budget>> callback) {
        try {
            budgetsRef(userId)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .get()
                    .addOnSuccessListener(snap -> {
                        List<Budget> list = new ArrayList<>();
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            Double limit = doc.getDouble("limitAmount");
                            Long updated = doc.getLong("updatedAt");
                            list.add(new Budget(
                                    doc.getId(),
                                    doc.getString("month") != null ? doc.getString("month") : "",
                                    doc.getString("category") != null ? doc.getString("category") : "",
                                    limit != null ? limit : 0.0,
                                    doc.getString("notes"),
                                    updated != null ? updated : 0L
                            ));
                        }
                        callback.onSuccess(list);
                    })
                    .addOnFailureListener(e -> callback.onError(mapError(e)));
        } catch (Exception e) {
            callback.onError("Error al leer presupuestos: " + e.getMessage());
        }
    }

    public void saveBudget(@NonNull String userId, @NonNull Budget budget,
                           @NonNull Callback<Void> callback) {
        try {
            budget.setUpdatedAt(System.currentTimeMillis());
            if (budget.getId() != null && !budget.getId().trim().isEmpty()) {
                budgetsRef(userId).document(budget.getId())
                        .set(budget.toFirestoreMap())
                        .addOnSuccessListener(u -> callback.onSuccess(null))
                        .addOnFailureListener(e -> callback.onError(mapError(e)));
            } else {
                budgetsRef(userId)
                        .add(budget.toFirestoreMap())
                        .addOnSuccessListener(ref -> {
                            budget.setId(ref.getId());
                            callback.onSuccess(null);
                        })
                        .addOnFailureListener(e -> callback.onError(mapError(e)));
            }
        } catch (Exception e) {
            callback.onError("Error al guardar presupuesto: " + e.getMessage());
        }
    }

    public void deleteBudget(@NonNull String userId, @NonNull String budgetId,
                             @NonNull Callback<Void> callback) {
        try {
            budgetsRef(userId).document(budgetId).delete()
                    .addOnSuccessListener(u -> callback.onSuccess(null))
                    .addOnFailureListener(e -> callback.onError(mapError(e)));
        } catch (Exception e) {
            callback.onError("Error al eliminar presupuesto: " + e.getMessage());
        }
    }

    // ==================== CLOUD FIRESTORE: METAS DE AHORRO ====================

    public void loadGoals(@NonNull String userId, @NonNull Callback<List<SavingsGoal>> callback) {
        try {
            goalsRef(userId)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .get()
                    .addOnSuccessListener(snap -> {
                        List<SavingsGoal> list = new ArrayList<>();
                        for (DocumentSnapshot doc : snap.getDocuments()) {
                            Double target = doc.getDouble("targetAmount");
                            Double current = doc.getDouble("currentAmount");
                            Long updated = doc.getLong("updatedAt");
                            list.add(new SavingsGoal(
                                    doc.getId(),
                                    doc.getString("title") != null ? doc.getString("title") : "",
                                    target != null ? target : 0.0,
                                    current != null ? current : 0.0,
                                    doc.getString("deadline"),
                                    doc.getString("notes"),
                                    updated != null ? updated : 0L
                            ));
                        }
                        callback.onSuccess(list);
                    })
                    .addOnFailureListener(e -> callback.onError(mapError(e)));
        } catch (Exception e) {
            callback.onError("Error al leer metas de ahorro: " + e.getMessage());
        }
    }

    public void saveGoal(@NonNull String userId, @NonNull SavingsGoal goal,
                         @NonNull Callback<Void> callback) {
        try {
            goal.setUpdatedAt(System.currentTimeMillis());
            if (goal.getId() != null && !goal.getId().trim().isEmpty()) {
                goalsRef(userId).document(goal.getId())
                        .set(goal.toFirestoreMap())
                        .addOnSuccessListener(u -> callback.onSuccess(null))
                        .addOnFailureListener(e -> callback.onError(mapError(e)));
            } else {
                goalsRef(userId)
                        .add(goal.toFirestoreMap())
                        .addOnSuccessListener(ref -> {
                            goal.setId(ref.getId());
                            callback.onSuccess(null);
                        })
                        .addOnFailureListener(e -> callback.onError(mapError(e)));
            }
        } catch (Exception e) {
            callback.onError("Error al guardar meta de ahorro: " + e.getMessage());
        }
    }

    public void deleteGoal(@NonNull String userId, @NonNull String goalId,
                           @NonNull Callback<Void> callback) {
        try {
            goalsRef(userId).document(goalId).delete()
                    .addOnSuccessListener(u -> callback.onSuccess(null))
                    .addOnFailureListener(e -> callback.onError(mapError(e)));
        } catch (Exception e) {
            callback.onError("Error al eliminar meta de ahorro: " + e.getMessage());
        }
    }

    private String mapError(Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "Sin conexión a Internet. Revisa tu red e intenta nuevamente.";
        }
        if (e instanceof FirebaseAuthInvalidUserException) {
            return "No existe una cuenta registrada con ese correo electrónico.";
        }
        if (e instanceof FirebaseAuthInvalidCredentialsException) {
            return "Correo o contraseña incorrectos.";
        }
        if (e instanceof FirebaseAuthUserCollisionException) {
            return "Ya existe una cuenta registrada con ese correo electrónico.";
        }
        if (e instanceof FirebaseAuthWeakPasswordException) {
            return "La contraseña es muy débil (usa mínimo 6 caracteres).";
        }
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException ffe = (FirebaseFirestoreException) e;
            if (ffe.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return "Acceso denegado por las reglas de Firestore (revisa firestore.rules).";
            }
            if (ffe.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return "Sin conexión con Cloud Firestore.";
            }
        }
        return e != null && e.getMessage() != null
                ? "Error de Firebase: " + e.getMessage()
                : "Error inesperado de Firebase.";
    }
}
