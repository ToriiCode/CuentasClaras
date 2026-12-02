package com.cuentasclaras.app.viewmodel;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.cuentasclaras.app.data.FirebaseManager;
import com.cuentasclaras.app.model.Budget;
import com.cuentasclaras.app.model.SavingsGoal;
import com.cuentasclaras.app.util.InputValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para Presupuestos Mensuales y Metas de Ahorro en Cloud Firestore.
 */
public class BudgetsGoalsViewModel extends ViewModel {

    private final FirebaseManager firebase = new FirebaseManager();
    private final MutableLiveData<List<Budget>> budgets = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<SavingsGoal>> goals = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<ResourceState<String>> status = new MutableLiveData<>(ResourceState.idle());

    public LiveData<List<Budget>> getBudgets() { return budgets; }
    public LiveData<List<SavingsGoal>> getGoals() { return goals; }
    public LiveData<ResourceState<String>> getStatus() { return status; }

    public void loadAll(@NonNull String userId) {
        status.setValue(ResourceState.loading());
        firebase.loadBudgets(userId, new FirebaseManager.Callback<List<Budget>>() {
            @Override public void onSuccess(List<Budget> data) {
                budgets.setValue(data);
                firebase.loadGoals(userId, new FirebaseManager.Callback<List<SavingsGoal>>() {
                    @Override public void onSuccess(List<SavingsGoal> goalData) {
                        goals.setValue(goalData);
                        status.setValue(ResourceState.idle());
                    }
                    @Override public void onError(@NonNull String msg) {
                        status.setValue(ResourceState.error(msg));
                    }
                });
            }
            @Override public void onError(@NonNull String msg) {
                status.setValue(ResourceState.error(msg));
            }
        });
    }

    public void saveBudget(@NonNull String userId, @Nullable String editingId,
                           String month, String category, String rawLimit, String notes) {
        if (!InputValidator.isValidMonthKey(month)) {
            status.setValue(ResourceState.error("El mes debe tener formato AAAA-MM (ej. 2026-12)."));
            return;
        }
        double limit = InputValidator.parsePositiveAmount(rawLimit);
        if (limit <= 0) {
            status.setValue(ResourceState.error("El límite mensual debe ser mayor a 0."));
            return;
        }
        if (budgets.getValue() != null) {
            String normCat = InputValidator.normalizeForComparison(category);
            for (Budget existing : budgets.getValue()) {
                boolean sameDoc = editingId != null && editingId.equals(existing.getId());
                if (!sameDoc && month.trim().equals(existing.getMonth())
                        && normCat.equals(InputValidator.normalizeForComparison(existing.getCategory()))) {
                    status.setValue(ResourceState.error("Ya existe un presupuesto para " + category + " en " + month + "."));
                    return;
                }
            }
        }

        Budget budget = new Budget(editingId, month.trim(), category.trim(), limit,
                notes != null ? notes.trim() : "", System.currentTimeMillis());
        status.setValue(ResourceState.loading());
        firebase.saveBudget(userId, budget, new FirebaseManager.Callback<Void>() {
            @Override public void onSuccess(Void u) {
                String msg = (editingId != null && !editingId.isEmpty())
                        ? "Presupuesto actualizado en Firestore." : "Presupuesto guardado en Firestore.";
                status.setValue(ResourceState.success("BUDGET_SAVED", msg));
                loadAll(userId);
            }
            @Override public void onError(@NonNull String msg) { status.setValue(ResourceState.error(msg)); }
        });
    }

    public void deleteBudget(@NonNull String userId, @NonNull String budgetId) {
        status.setValue(ResourceState.loading());
        firebase.deleteBudget(userId, budgetId, new FirebaseManager.Callback<Void>() {
            @Override public void onSuccess(Void u) {
                status.setValue(ResourceState.success("BUDGET_DELETED", "Presupuesto eliminado de Firestore."));
                loadAll(userId);
            }
            @Override public void onError(@NonNull String msg) { status.setValue(ResourceState.error(msg)); }
        });
    }

    public void saveGoal(@NonNull String userId, @Nullable String editingId,
                         String title, String rawTarget, String rawCurrent, String deadline, String notes) {
        if (!InputValidator.isNotBlank(title)) {
            status.setValue(ResourceState.error("El nombre de la meta es obligatorio."));
            return;
        }
        double target = InputValidator.parsePositiveAmount(rawTarget);
        if (target <= 0) {
            status.setValue(ResourceState.error("El monto objetivo debe ser mayor a 0."));
            return;
        }
        double current = InputValidator.parseNonNegativeAmount(rawCurrent);
        if (current < 0) {
            status.setValue(ResourceState.error("El monto ahorrado debe ser igual o mayor a 0."));
            return;
        }
        if (goals.getValue() != null) {
            String normTitle = InputValidator.normalizeForComparison(title);
            for (SavingsGoal existing : goals.getValue()) {
                boolean sameDoc = editingId != null && editingId.equals(existing.getId());
                if (!sameDoc && normTitle.equals(InputValidator.normalizeForComparison(existing.getTitle()))) {
                    status.setValue(ResourceState.error("Ya existe una meta llamada \"" + title.trim() + "\"."));
                    return;
                }
            }
        }

        SavingsGoal goal = new SavingsGoal(editingId, title.trim(), target, current,
                deadline != null ? deadline.trim() : "", notes != null ? notes.trim() : "",
                System.currentTimeMillis());
        status.setValue(ResourceState.loading());
        firebase.saveGoal(userId, goal, new FirebaseManager.Callback<Void>() {
            @Override public void onSuccess(Void u) {
                String msg = (editingId != null && !editingId.isEmpty())
                        ? "Meta actualizada en Firestore." : "Meta guardada en Firestore.";
                status.setValue(ResourceState.success("GOAL_SAVED", msg));
                loadAll(userId);
            }
            @Override public void onError(@NonNull String msg) { status.setValue(ResourceState.error(msg)); }
        });
    }

    public void deleteGoal(@NonNull String userId, @NonNull String goalId) {
        status.setValue(ResourceState.loading());
        firebase.deleteGoal(userId, goalId, new FirebaseManager.Callback<Void>() {
            @Override public void onSuccess(Void u) {
                status.setValue(ResourceState.success("GOAL_DELETED", "Meta eliminada de Firestore."));
                loadAll(userId);
            }
            @Override public void onError(@NonNull String msg) { status.setValue(ResourceState.error(msg)); }
        });
    }
}
