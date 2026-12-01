package com.cuentasclaras.app.data.repository;

import androidx.annotation.NonNull;

import com.cuentasclaras.app.data.remote.FirestoreDataSource;
import com.cuentasclaras.app.data.remote.model.Budget;
import com.cuentasclaras.app.data.remote.model.SavingsGoal;

import java.util.List;

/**
 * Repositorio remoto para presupuestos mensuales y metas de ahorro en Cloud Firestore.
 */
public class CloudFinanceRepository {

    private final FirestoreDataSource dataSource;

    public CloudFinanceRepository() {
        this.dataSource = new FirestoreDataSource();
    }

    public void loadBudgets(@NonNull String userId,
                            @NonNull FirestoreDataSource.FirestoreCallback<List<Budget>> callback) {
        dataSource.loadBudgets(userId, callback);
    }

    public void saveBudget(@NonNull String userId, @NonNull Budget budget,
                           @NonNull FirestoreDataSource.FirestoreCallback<Void> callback) {
        dataSource.saveBudget(userId, budget, callback);
    }

    public void deleteBudget(@NonNull String userId, @NonNull String budgetId,
                             @NonNull FirestoreDataSource.FirestoreCallback<Void> callback) {
        dataSource.deleteBudget(userId, budgetId, callback);
    }

    public void loadGoals(@NonNull String userId,
                          @NonNull FirestoreDataSource.FirestoreCallback<List<SavingsGoal>> callback) {
        dataSource.loadGoals(userId, callback);
    }

    public void saveGoal(@NonNull String userId, @NonNull SavingsGoal goal,
                         @NonNull FirestoreDataSource.FirestoreCallback<Void> callback) {
        dataSource.saveGoal(userId, goal, callback);
    }

    public void deleteGoal(@NonNull String userId, @NonNull String goalId,
                           @NonNull FirestoreDataSource.FirestoreCallback<Void> callback) {
        dataSource.deleteGoal(userId, goalId, callback);
    }
}
