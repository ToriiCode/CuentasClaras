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
                editingBudgetId = budget.getId();
                binding.tvBudgetFormTitle.setText("Editar presupuesto");
                binding.etBudgetMonth.setText(budget.getMonth());
                selectBudgetCategory(budget.getCategory());
                binding.etBudgetLimit.setText(String.valueOf(budget.getLimitAmount()));
                binding.etBudgetNotes.setText(budget.getNotes());
                binding.btnSaveBudget.setText("Actualizar presupuesto");
                binding.btnCancelBudgetEdit.setVisibility(View.VISIBLE);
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
                editingGoalId = goal.getId();
                binding.tvGoalFormTitle.setText("Editar meta de ahorro");
                binding.etGoalTitle.setText(goal.getTitle());
                binding.etGoalTarget.setText(String.valueOf(goal.getTargetAmount()));
                binding.etGoalCurrent.setText(String.valueOf(goal.getCurrentAmount()));
                binding.etGoalDeadline.setText(goal.getDeadline());
                binding.etGoalNotes.setText(goal.getNotes());
                binding.btnSaveGoal.setText("Actualizar meta");
                binding.btnCancelGoalEdit.setVisibility(View.VISIBLE);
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

    private void setupListeners() {
        binding.btnSaveBudget.setOnClickListener(v -> {
            String month = getTextSafe(binding.etBudgetMonth.getText());
            String category = binding.spBudgetCategory.getSelectedItem() != null
                    ? binding.spBudgetCategory.getSelectedItem().toString() : "Presupuesto General";
            String limit = getTextSafe(binding.etBudgetLimit.getText());
            String notes = getTextSafe(binding.etBudgetNotes.getText());
            viewModel.saveBudget(currentUserId, editingBudgetId, month, category, limit, notes);
        });

        binding.btnCancelBudgetEdit.setOnClickListener(v -> resetBudgetForm());

        binding.btnSaveGoal.setOnClickListener(v -> {
            String title = getTextSafe(binding.etGoalTitle.getText());
            String target = getTextSafe(binding.etGoalTarget.getText());
            String current = getTextSafe(binding.etGoalCurrent.getText());
            String deadline = getTextSafe(binding.etGoalDeadline.getText());
            String notes = getTextSafe(binding.etGoalNotes.getText());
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
        editingBudgetId = null;
        binding.tvBudgetFormTitle.setText("Nuevo presupuesto mensual");
        binding.etBudgetMonth.setText(currentMonth);
        binding.spBudgetCategory.setSelection(0);
        binding.etBudgetLimit.setText("");
        binding.etBudgetNotes.setText("");
        binding.btnSaveBudget.setText("Guardar presupuesto");
        binding.btnCancelBudgetEdit.setVisibility(View.GONE);
    }

    private void resetGoalForm() {
        editingGoalId = null;
        binding.tvGoalFormTitle.setText("Nueva meta de ahorro");
        binding.etGoalTitle.setText("");
        binding.etGoalTarget.setText("");
        binding.etGoalCurrent.setText("");
        binding.etGoalDeadline.setText("");
        binding.etGoalNotes.setText("");
        binding.btnSaveGoal.setText("Guardar meta");
        binding.btnCancelGoalEdit.setVisibility(View.GONE);
    }

    private String getTextSafe(CharSequence text) {
        return text != null ? text.toString() : "";
    }
}
