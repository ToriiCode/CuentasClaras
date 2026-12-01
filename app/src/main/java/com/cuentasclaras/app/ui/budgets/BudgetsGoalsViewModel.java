package com.cuentasclaras.app.ui.budgets;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.cuentasclaras.app.data.remote.FirestoreDataSource;
import com.cuentasclaras.app.data.remote.model.Budget;
import com.cuentasclaras.app.data.remote.model.SavingsGoal;
import com.cuentasclaras.app.data.repository.CloudFinanceRepository;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.InputValidator;

import java.util.ArrayList;
import java.util.List;

/**
 * ViewModel para gestionar el CRUD completo de presupuestos mensuales y metas de ahorro
 * en Cloud Firestore, aplicando validaciones y detección de duplicados antes de guardar.
 */
public class BudgetsGoalsViewModel extends ViewModel {

    private final CloudFinanceRepository repository;
    private final MutableLiveData<List<Budget>> budgets = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<SavingsGoal>> goals = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<ResourceState<String>> status = new MutableLiveData<>(ResourceState.idle());

    public BudgetsGoalsViewModel() {
        this.repository = new CloudFinanceRepository();
    }

    public LiveData<List<Budget>> getBudgets() {
        return budgets;
    }

    public LiveData<List<SavingsGoal>> getGoals() {
        return goals;
    }

    public LiveData<ResourceState<String>> getStatus() {
        return status;
    }

    public void loadAll(@NonNull String userId) {
        status.setValue(ResourceState.loading());
        repository.loadBudgets(userId, new FirestoreDataSource.FirestoreCallback<List<Budget>>() {
            @Override
            public void onSuccess(List<Budget> data) {
                budgets.setValue(data);
                loadGoalsInternal(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    private void loadGoalsInternal(@NonNull String userId) {
        repository.loadGoals(userId, new FirestoreDataSource.FirestoreCallback<List<SavingsGoal>>() {
            @Override
            public void onSuccess(List<SavingsGoal> data) {
                goals.setValue(data);
                status.setValue(ResourceState.idle());
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    public void saveBudget(@NonNull String userId,
                           @Nullable String editingId,
                           String month,
                           String category,
                           String rawLimit,
                           String notes) {
        if (!InputValidator.isValidMonthKey(month)) {
            status.setValue(ResourceState.error("El mes debe tener formato AAAA-MM (ej. 2026-12)."));
            return;
        }
        if (!InputValidator.isNotBlank(category)) {
            status.setValue(ResourceState.error("Selecciona una categoría para el presupuesto."));
            return;
        }
        double limit = InputValidator.parsePositiveAmount(rawLimit);
        if (limit <= 0) {
            status.setValue(ResourceState.error("El límite mensual debe ser un número mayor a 0."));
            return;
        }

        // Control de duplicados: un solo presupuesto por (mes + categoría)
        List<Budget> currentList = budgets.getValue();
        if (currentList != null) {
            String normCat = InputValidator.normalizeForComparison(category);
            for (Budget existing : currentList) {
                boolean isSameDoc = editingId != null && editingId.equals(existing.getId());
                if (!isSameDoc
                        && month.trim().equals(existing.getMonth())
                        && normCat.equals(InputValidator.normalizeForComparison(existing.getCategory()))) {
                    status.setValue(ResourceState.error(
                            "Ya existe un presupuesto para " + category + " en " + month + "."));
                    return;
                }
            }
        }

        Budget budget = new Budget(
                editingId,
                month.trim(),
                category.trim(),
                limit,
                notes != null ? notes.trim() : "",
                System.currentTimeMillis()
        );

        status.setValue(ResourceState.loading());
        repository.saveBudget(userId, budget, new FirestoreDataSource.FirestoreCallback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                String msg = (editingId != null && !editingId.isEmpty())
                        ? "Presupuesto actualizado en Firestore."
                        : "Presupuesto guardado en Firestore.";
                status.setValue(ResourceState.success("BUDGET_SAVED", msg));
                loadAll(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    public void deleteBudget(@NonNull String userId, @NonNull String budgetId) {
        status.setValue(ResourceState.loading());
        repository.deleteBudget(userId, budgetId, new FirestoreDataSource.FirestoreCallback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                status.setValue(ResourceState.success("BUDGET_DELETED", "Presupuesto eliminado de Firestore."));
                loadAll(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    public void saveGoal(@NonNull String userId,
                         @Nullable String editingId,
                         String title,
                         String rawTarget,
                         String rawCurrent,
                         String deadline,
                         String notes) {
        if (!InputValidator.isNotBlank(title)) {
            status.setValue(ResourceState.error("El nombre de la meta de ahorro es obligatorio."));
            return;
        }
        double target = InputValidator.parsePositiveAmount(rawTarget);
        if (target <= 0) {
            status.setValue(ResourceState.error("El monto objetivo debe ser mayor a 0."));
            return;
        }
        double current = InputValidator.parseNonNegativeAmount(rawCurrent);
        if (current < 0) {
            status.setValue(ResourceState.error("El monto ahorrado debe ser un número igual o mayor a 0."));
            return;
        }

        // Control de duplicados por título de meta
        List<SavingsGoal> currentList = goals.getValue();
        if (currentList != null) {
            String normTitle = InputValidator.normalizeForComparison(title);
            for (SavingsGoal existing : currentList) {
                boolean isSameDoc = editingId != null && editingId.equals(existing.getId());
                if (!isSameDoc && normTitle.equals(InputValidator.normalizeForComparison(existing.getTitle()))) {
                    status.setValue(ResourceState.error("Ya existe una meta con el nombre \"" + title.trim() + "\"."));
                    return;
                }
            }
        }

        SavingsGoal goal = new SavingsGoal(
                editingId,
                title.trim(),
                target,
                current,
                deadline != null ? deadline.trim() : "",
                notes != null ? notes.trim() : "",
                System.currentTimeMillis()
        );

        status.setValue(ResourceState.loading());
        repository.saveGoal(userId, goal, new FirestoreDataSource.FirestoreCallback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                String msg = (editingId != null && !editingId.isEmpty())
                        ? "Meta de ahorro actualizada en Firestore."
                        : "Meta de ahorro guardada en Firestore.";
                status.setValue(ResourceState.success("GOAL_SAVED", msg));
                loadAll(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }

    public void deleteGoal(@NonNull String userId, @NonNull String goalId) {
        status.setValue(ResourceState.loading());
        repository.deleteGoal(userId, goalId, new FirestoreDataSource.FirestoreCallback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                status.setValue(ResourceState.success("GOAL_DELETED", "Meta de ahorro eliminada de Firestore."));
                loadAll(userId);
            }

            @Override
            public void onError(String message) {
                status.setValue(ResourceState.error(message));
            }
        });
    }
}
