package com.cuentasclaras.app.ui.budgets;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.remote.model.Budget;
import com.cuentasclaras.app.data.remote.model.SavingsGoal;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivityBudgetsGoalsBinding;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.LiveValidationWatcher;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseUser;

/**
 * Pantalla CRUD remoto con Cloud Firestore para Presupuestos Mensuales y Metas de Ahorro.
 * Valida antes de guardar, refresca el listado y solicita confirmación (AlertDialog) al eliminar.
 */
public class BudgetsGoalsActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_CURRENT_MONTH = "extra_current_month";
    public static final String EXTRA_MONTH_EXPENSE_TOTAL = "extra_month_expense_total";

    private ActivityBudgetsGoalsBinding binding;
    private BudgetsGoalsViewModel viewModel;
    private BudgetAdapter budgetAdapter;
    private SavingsGoalAdapter goalAdapter;

    private String currentUserId;
    private String currentMonth;
    private String editingBudgetId = null;
    private String editingGoalId = null;
    private boolean suppressLiveValidation = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityBudgetsGoalsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        FirebaseUser user = new AuthRepository().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        currentUserId = user.getUid();

        currentMonth = getIntent().getStringExtra(EXTRA_CURRENT_MONTH);
        if (currentMonth == null || currentMonth.isEmpty()) {
            currentMonth = CurrencyFormatter.getCurrentMonthKey();
        }
        double monthExpenses = getIntent().getDoubleExtra(EXTRA_MONTH_EXPENSE_TOTAL, 0.0);

        binding.toolbarBudgets.setNavigationOnClickListener(v -> finish());
        binding.etBudgetMonth.setText(currentMonth);
        binding.tvMonthExpenseBanner.setText("Mes " + currentMonth
                + " · Gasto local acumulado: " + CurrencyFormatter.formatCurrency(monthExpenses));

        setupTabs();
        setupRecyclerViews();
        setupLiveValidation();
        setupListeners();

        viewModel = new ViewModelProvider(this).get(BudgetsGoalsViewModel.class);
        observeViewModel();
        viewModel.loadAll(currentUserId);
    }

    private void setupTabs() {
        binding.tabLayoutCloud.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                boolean showBudgets = tab.getPosition() == 0;
                binding.sectionBudgets.setVisibility(showBudgets ? View.VISIBLE : View.GONE);
                binding.sectionGoals.setVisibility(showBudgets ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private void setupRecyclerViews() {
        budgetAdapter = new BudgetAdapter(new BudgetAdapter.OnBudgetActionListener() {
            @Override
            public void onEdit(Budget budget) {
                suppressLiveValidation = true;
                editingBudgetId = budget.getId();
                binding.tvBudgetFormTitle.setText("Editar presupuesto");
                binding.etBudgetMonth.setText(budget.getMonth());
                selectBudgetCategory(budget.getCategory());
                binding.etBudgetLimit.setText(String.valueOf(budget.getLimitAmount()));
                binding.etBudgetNotes.setText(budget.getNotes());
                binding.tilBudgetMonth.setError(null);
                binding.tilBudgetLimit.setError(null);
                binding.btnSaveBudget.setText("Actualizar presupuesto");
                binding.btnCancelBudgetEdit.setVisibility(View.VISIBLE);
                suppressLiveValidation = false;
            }

            @Override
            public void onDelete(Budget budget) {
                new AlertDialog.Builder(BudgetsGoalsActivity.this)
                        .setTitle(R.string.dialog_confirm_delete_title)
                        .setMessage("¿Eliminar el presupuesto de " + budget.getCategory()
                                + " (" + budget.getMonth() + ") en Firestore?")
                        .setPositiveButton(R.string.action_delete, (d, w) ->
                                viewModel.deleteBudget(currentUserId, budget.getId()))
                        .setNegativeButton(R.string.action_cancel, null)
                        .show();
            }
        });
        binding.rvBudgets.setLayoutManager(new LinearLayoutManager(this));
        binding.rvBudgets.setAdapter(budgetAdapter);

        goalAdapter = new SavingsGoalAdapter(new SavingsGoalAdapter.OnGoalActionListener() {
            @Override
            public void onEdit(SavingsGoal goal) {
                suppressLiveValidation = true;
                editingGoalId = goal.getId();
                binding.tvGoalFormTitle.setText("Editar meta de ahorro");
                binding.etGoalTitle.setText(goal.getTitle());
                binding.etGoalTarget.setText(String.valueOf(goal.getTargetAmount()));
                binding.etGoalCurrent.setText(String.valueOf(goal.getCurrentAmount()));
                binding.etGoalDeadline.setText(goal.getDeadline());
                binding.etGoalNotes.setText(goal.getNotes());
                binding.tilGoalTitle.setError(null);
                binding.tilGoalTarget.setError(null);
                binding.tilGoalCurrent.setError(null);
                binding.btnSaveGoal.setText("Actualizar meta");
                binding.btnCancelGoalEdit.setVisibility(View.VISIBLE);
                suppressLiveValidation = false;
            }

            @Override
            public void onDelete(SavingsGoal goal) {
                new AlertDialog.Builder(BudgetsGoalsActivity.this)
                        .setTitle(R.string.dialog_confirm_delete_title)
                        .setMessage("¿Eliminar la meta de ahorro \"" + goal.getTitle() + "\" de Firestore?")
                        .setPositiveButton(R.string.action_delete, (d, w) ->
                                viewModel.deleteGoal(currentUserId, goal.getId()))
                        .setNegativeButton(R.string.action_cancel, null)
                        .show();
            }
        });
        binding.rvGoals.setLayoutManager(new LinearLayoutManager(this));
        binding.rvGoals.setAdapter(goalAdapter);
    }

    private void setupLiveValidation() {
        binding.etBudgetMonth.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateBudgetMonthField(text);
            }
        }));
        binding.etBudgetLimit.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateBudgetLimitField(text);
            }
        }));
        binding.etGoalTitle.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateGoalTitleField(text);
            }
        }));
        binding.etGoalTarget.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateGoalTargetField(text);
            }
        }));
        binding.etGoalCurrent.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateGoalCurrentField(text);
            }
        }));
    }

    private boolean validateBudgetMonthField(String month) {
        if (!InputValidator.isNotBlank(month)) {
            binding.tilBudgetMonth.setError("Campo obligatorio");
            return false;
        }
        if (!InputValidator.isValidMonthKey(month)) {
            binding.tilBudgetMonth.setError("Usa formato AAAA-MM (ej. 2026-12)");
            return false;
        }
        binding.tilBudgetMonth.setError(null);
        return true;
    }

    private boolean validateBudgetLimitField(String rawLimit) {
        if (!InputValidator.isNotBlank(rawLimit)) {
            binding.tilBudgetLimit.setError("Campo obligatorio");
            return false;
        }
        if (InputValidator.parsePositiveAmount(rawLimit) <= 0) {
            binding.tilBudgetLimit.setError("Debe ser un monto mayor a 0");
            return false;
        }
        binding.tilBudgetLimit.setError(null);
        return true;
    }

    private boolean validateGoalTitleField(String title) {
        if (!InputValidator.isNotBlank(title)) {
            binding.tilGoalTitle.setError("Campo obligatorio");
            return false;
        }
        if (title.trim().length() < 2) {
            binding.tilGoalTitle.setError("Escribe al menos 2 caracteres");
            return false;
        }
        binding.tilGoalTitle.setError(null);
        return true;
    }

    private boolean validateGoalTargetField(String rawTarget) {
        if (!InputValidator.isNotBlank(rawTarget)) {
            binding.tilGoalTarget.setError("Campo obligatorio");
            return false;
        }
        if (InputValidator.parsePositiveAmount(rawTarget) <= 0) {
            binding.tilGoalTarget.setError("Debe ser un monto mayor a 0");
            return false;
        }
        binding.tilGoalTarget.setError(null);
        return true;
    }

    private boolean validateGoalCurrentField(String rawCurrent) {
        if (InputValidator.parseNonNegativeAmount(rawCurrent) < 0) {
            binding.tilGoalCurrent.setError("Debe ser un número igual o mayor a 0");
            return false;
        }
        binding.tilGoalCurrent.setError(null);
        return true;
    }

    private void setupListeners() {
        binding.btnSaveBudget.setOnClickListener(v -> {
            String month = getTextSafe(binding.etBudgetMonth.getText());
            String category = binding.spBudgetCategory.getSelectedItem() != null
                    ? binding.spBudgetCategory.getSelectedItem().toString() : "Presupuesto General";
            String limit = getTextSafe(binding.etBudgetLimit.getText());
            String notes = getTextSafe(binding.etBudgetNotes.getText());

            boolean monthOk = validateBudgetMonthField(month);
            boolean limitOk = validateBudgetLimitField(limit);
            if (!monthOk || !limitOk) {
                return;
            }
            viewModel.saveBudget(currentUserId, editingBudgetId, month, category, limit, notes);
        });

        binding.btnCancelBudgetEdit.setOnClickListener(v -> resetBudgetForm());

        binding.btnSaveGoal.setOnClickListener(v -> {
            String title = getTextSafe(binding.etGoalTitle.getText());
            String target = getTextSafe(binding.etGoalTarget.getText());
            String current = getTextSafe(binding.etGoalCurrent.getText());
            String deadline = getTextSafe(binding.etGoalDeadline.getText());
            String notes = getTextSafe(binding.etGoalNotes.getText());

            boolean titleOk = validateGoalTitleField(title);
            boolean targetOk = validateGoalTargetField(target);
            boolean currentOk = validateGoalCurrentField(current);
            if (!titleOk || !targetOk || !currentOk) {
                return;
            }
            viewModel.saveGoal(currentUserId, editingGoalId, title, target, current, deadline, notes);
        });

        binding.btnCancelGoalEdit.setOnClickListener(v -> resetGoalForm());
    }

    private void observeViewModel() {
        viewModel.getBudgets().observe(this, list -> {
            budgetAdapter.submitList(list);
            binding.tvEmptyBudgets.setVisibility(
                    (list == null || list.isEmpty()) ? View.VISIBLE : View.GONE);
        });

        viewModel.getGoals().observe(this, list -> {
            goalAdapter.submitList(list);
            binding.tvEmptyGoals.setVisibility(
                    (list == null || list.isEmpty()) ? View.VISIBLE : View.GONE);
        });

        viewModel.getStatus().observe(this, state -> {
            if (state == null) {
                return;
            }
            binding.pbCloudLoading.setVisibility(
                    state.getStatus() == ResourceState.Status.LOADING ? View.VISIBLE : View.GONE);

            if (state.getStatus() == ResourceState.Status.SUCCESS) {
                if (state.getMessage() != null) {
                    Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_SHORT).show();
                }
                if ("BUDGET_SAVED".equals(state.getData())) {
                    resetBudgetForm();
                } else if ("GOAL_SAVED".equals(state.getData())) {
                    resetGoalForm();
                }
            } else if (state.getStatus() == ResourceState.Status.ERROR && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void selectBudgetCategory(String category) {
        if (binding.spBudgetCategory.getAdapter() instanceof ArrayAdapter) {
            @SuppressWarnings("unchecked")
            ArrayAdapter<CharSequence> adapter = (ArrayAdapter<CharSequence>) binding.spBudgetCategory.getAdapter();
            int idx = adapter.getPosition(category);
            if (idx >= 0) {
                binding.spBudgetCategory.setSelection(idx);
            }
        }
    }

    private void resetBudgetForm() {
        suppressLiveValidation = true;
        editingBudgetId = null;
        binding.tvBudgetFormTitle.setText("Nuevo presupuesto mensual");
        binding.etBudgetMonth.setText(currentMonth);
        binding.spBudgetCategory.setSelection(0);
        binding.etBudgetLimit.setText("");
        binding.etBudgetNotes.setText("");
        binding.tilBudgetMonth.setError(null);
        binding.tilBudgetLimit.setError(null);
        binding.btnSaveBudget.setText("Guardar presupuesto");
        binding.btnCancelBudgetEdit.setVisibility(View.GONE);
        suppressLiveValidation = false;
    }

    private void resetGoalForm() {
        suppressLiveValidation = true;
        editingGoalId = null;
        binding.tvGoalFormTitle.setText("Nueva meta de ahorro");
        binding.etGoalTitle.setText("");
        binding.etGoalTarget.setText("");
        binding.etGoalCurrent.setText("");
        binding.etGoalDeadline.setText("");
        binding.etGoalNotes.setText("");
        binding.tilGoalTitle.setError(null);
        binding.tilGoalTarget.setError(null);
        binding.tilGoalCurrent.setError(null);
        binding.btnSaveGoal.setText("Guardar meta");
        binding.btnCancelGoalEdit.setVisibility(View.GONE);
        suppressLiveValidation = false;
    }

    private String getTextSafe(CharSequence text) {
        return text != null ? text.toString() : "";
    }
}
