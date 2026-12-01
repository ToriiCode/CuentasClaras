package com.cuentasclaras.app.data.remote;

import androidx.annotation.NonNull;

import com.cuentasclaras.app.data.remote.model.Budget;
import com.cuentasclaras.app.data.remote.model.SavingsGoal;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

/**
 * Fuente de datos remota sobre Cloud Firestore para CRUD de presupuestos mensuales
 * y metas de ahorro aislados bajo users/{userId}/.
 */
public class FirestoreDataSource {

    public interface FirestoreCallback<T> {
        void onSuccess(T data);

        void onError(String message);
    }

    private static final String COLLECTION_USERS = "users";
    private static final String SUBCOLLECTION_BUDGETS = "budgets";
    private static final String SUBCOLLECTION_GOALS = "savingsGoals";

    private final FirebaseFirestore firestore;

    public FirestoreDataSource() {
        this.firestore = FirebaseFirestore.getInstance();
    }

    private CollectionReference budgetsRef(@NonNull String userId) {
        return firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_BUDGETS);
    }

    private CollectionReference goalsRef(@NonNull String userId) {
        return firestore.collection(COLLECTION_USERS)
                .document(userId)
                .collection(SUBCOLLECTION_GOALS);
    }

    // ==================== CRUD PRESUPUESTOS ====================

    public void loadBudgets(@NonNull String userId, @NonNull FirestoreCallback<List<Budget>> callback) {
        try {
            budgetsRef(userId)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        List<Budget> list = new ArrayList<>();
                        for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                            Double limit = doc.getDouble("limitAmount");
                            Long updatedAt = doc.getLong("updatedAt");
                            list.add(new Budget(
                                    doc.getId(),
                                    doc.getString("month") != null ? doc.getString("month") : "",
                                    doc.getString("category") != null ? doc.getString("category") : "",
                                    limit != null ? limit : 0.0,
                                    doc.getString("notes"),
                                    updatedAt != null ? updatedAt : 0L
                            ));
                        }
                        callback.onSuccess(list);
                    })
                    .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
        } catch (Exception e) {
            callback.onError("Error al consultar presupuestos: " + e.getMessage());
        }
    }

    public void saveBudget(@NonNull String userId, @NonNull Budget budget,
                           @NonNull FirestoreCallback<Void> callback) {
        try {
            budget.setUpdatedAt(System.currentTimeMillis());
            if (budget.getId() != null && !budget.getId().trim().isEmpty()) {
                budgetsRef(userId)
                        .document(budget.getId())
                        .set(budget.toFirestoreMap())
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
            } else {
                budgetsRef(userId)
                        .add(budget.toFirestoreMap())
                        .addOnSuccessListener(docRef -> {
                            budget.setId(docRef.getId());
                            callback.onSuccess(null);
                        })
                        .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
            }
        } catch (Exception e) {
            callback.onError("Error al guardar presupuesto: " + e.getMessage());
        }
    }

    public void deleteBudget(@NonNull String userId, @NonNull String budgetId,
                             @NonNull FirestoreCallback<Void> callback) {
        try {
            budgetsRef(userId)
                    .document(budgetId)
                    .delete()
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
        } catch (Exception e) {
            callback.onError("Error al eliminar presupuesto: " + e.getMessage());
        }
    }

    // ==================== CRUD METAS DE AHORRO ====================

    public void loadGoals(@NonNull String userId, @NonNull FirestoreCallback<List<SavingsGoal>> callback) {
        try {
            goalsRef(userId)
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        List<SavingsGoal> list = new ArrayList<>();
                        for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                            Double target = doc.getDouble("targetAmount");
                            Double current = doc.getDouble("currentAmount");
                            Long updatedAt = doc.getLong("updatedAt");
                            list.add(new SavingsGoal(
                                    doc.getId(),
                                    doc.getString("title") != null ? doc.getString("title") : "",
                                    target != null ? target : 0.0,
                                    current != null ? current : 0.0,
                                    doc.getString("deadline"),
                                    doc.getString("notes"),
                                    updatedAt != null ? updatedAt : 0L
                            ));
                        }
                        callback.onSuccess(list);
                    })
                    .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
        } catch (Exception e) {
            callback.onError("Error al consultar metas de ahorro: " + e.getMessage());
        }
    }

    public void saveGoal(@NonNull String userId, @NonNull SavingsGoal goal,
                         @NonNull FirestoreCallback<Void> callback) {
        try {
            goal.setUpdatedAt(System.currentTimeMillis());
            if (goal.getId() != null && !goal.getId().trim().isEmpty()) {
                goalsRef(userId)
                        .document(goal.getId())
                        .set(goal.toFirestoreMap())
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
            } else {
                goalsRef(userId)
                        .add(goal.toFirestoreMap())
                        .addOnSuccessListener(docRef -> {
                            goal.setId(docRef.getId());
                            callback.onSuccess(null);
                        })
                        .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
            }
        } catch (Exception e) {
            callback.onError("Error al guardar meta de ahorro: " + e.getMessage());
        }
    }

    public void deleteGoal(@NonNull String userId, @NonNull String goalId,
                           @NonNull FirestoreCallback<Void> callback) {
        try {
            goalsRef(userId)
                    .document(goalId)
                    .delete()
                    .addOnSuccessListener(unused -> callback.onSuccess(null))
                    .addOnFailureListener(e -> callback.onError(mapFirestoreError(e)));
        } catch (Exception e) {
            callback.onError("Error al eliminar meta de ahorro: " + e.getMessage());
        }
    }

    private String mapFirestoreError(Exception e) {
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException ffe = (FirebaseFirestoreException) e;
            if (ffe.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return "Acceso denegado por las reglas de Firestore. Verifica tu sesión y firestore.rules.";
            }
            if (ffe.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return "Sin conexión con Firestore. Revisa tu acceso a Internet.";
            }
        }
        return e != null && e.getMessage() != null
                ? "Error de Firestore: " + e.getMessage()
                : "Error al comunicarse con Cloud Firestore.";
    }
}
