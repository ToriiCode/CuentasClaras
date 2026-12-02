package com.cuentasclaras.app.ui.savings;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.local.model.SavingsEntry;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivitySavingsVaultBinding;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.LiveValidationWatcher;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

/**
 * Pantalla dedicada de Bóveda de Ahorros.
 * Permite agregar aportes, realizar retiros justificados por emergencia con confirmación,
 * y visualizar el porcentaje de mejora en ahorros frente al mes anterior (+X% / -X%).
 */
public class SavingsVaultActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_USER_NAME = "extra_user_name";

    private ActivitySavingsVaultBinding binding;
    private SavingsVaultViewModel viewModel;
    private SavingsEntryAdapter adapter;
    private String currentUserId;
    private boolean suppressLiveValidation = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivitySavingsVaultBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        FirebaseUser user = new AuthRepository().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        currentUserId = user.getUid();

        String userName = getIntent().getStringExtra(EXTRA_USER_NAME);
        if (userName != null && !userName.trim().isEmpty()) {
            binding.toolbarSavings.setSubtitle("Bóveda personal de " + userName);
        }
        binding.toolbarSavings.setNavigationOnClickListener(v -> finish());

        setupRecyclerView();
        setupLiveValidation();
        setupListeners();

        viewModel = new ViewModelProvider(this).get(SavingsVaultViewModel.class);
        observeViewModel();
        viewModel.loadEntries(currentUserId);
    }

    private void setupRecyclerView() {
        adapter = new SavingsEntryAdapter(this::confirmDeleteEntry);
        binding.rvSavingsEntries.setLayoutManager(new LinearLayoutManager(this));
        binding.rvSavingsEntries.setAdapter(adapter);
    }

    private void setupLiveValidation() {
        binding.etSavingsAmount.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateAmountField(text);
            }
        }));
        binding.etSavingsNote.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                binding.tilSavingsNote.setError(null);
            }
        }));
    }

    private boolean validateAmountField(String rawAmount) {
        if (!InputValidator.isNotBlank(rawAmount)) {
            binding.tilSavingsAmount.setError("Campo obligatorio");
            return false;
        }
        if (InputValidator.parsePositiveAmount(rawAmount) <= 0) {
            binding.tilSavingsAmount.setError("Ingresa un monto numérico mayor a 0");
            return false;
        }
        binding.tilSavingsAmount.setError(null);
        return true;
    }

    private void setupListeners() {
        binding.btnQuick5k.setOnClickListener(v -> fillQuickAmount("5000"));
        binding.btnQuick10k.setOnClickListener(v -> fillQuickAmount("10000"));
        binding.btnQuick25k.setOnClickListener(v -> fillQuickAmount("25000"));

        binding.btnAddSavings.setOnClickListener(v -> {
            String rawAmount = getTextSafe(binding.etSavingsAmount.getText());
            String note = getTextSafe(binding.etSavingsNote.getText());
            if (!validateAmountField(rawAmount)) {
                return;
            }
            viewModel.addDeposit(currentUserId, rawAmount, note);
        });

        binding.btnEmergencyWithdraw.setOnClickListener(v -> {
            String rawAmount = getTextSafe(binding.etSavingsAmount.getText());
            String note = getTextSafe(binding.etSavingsNote.getText());
            if (!validateAmountField(rawAmount)) {
                return;
            }
            if (!InputValidator.isNotBlank(note)) {
                binding.tilSavingsNote.setError("Campo obligatorio para retiro de emergencia");
                return;
            }
            double amount = InputValidator.parsePositiveAmount(rawAmount);
            double available = viewModel.getCurrentVaultBalance();
            if (amount > available) {
                binding.tilSavingsAmount.setError(
                        "Disponible en bóveda: " + CurrencyFormatter.formatCurrency(available));
                return;
            }

            // Confirmación obligatoria antes de tocar el fondo de emergencias
            new AlertDialog.Builder(this)
                    .setTitle("Confirmar retiro de emergencia")
                    .setMessage("¿Seguro que necesitas retirar "
                            + CurrencyFormatter.formatCurrency(amount)
                            + " de tus ahorros por \"" + note.trim() + "\"?")
                    .setPositiveButton("Retirar", (d, w) ->
                            viewModel.withdrawEmergency(currentUserId, rawAmount, note))
                    .setNegativeButton(R.string.action_cancel, null)
                    .show();
        });
    }

    private void fillQuickAmount(String amountText) {
        binding.etSavingsAmount.setText(amountText);
        binding.tilSavingsAmount.setError(null);
    }

    private void observeViewModel() {
        viewModel.getStats().observe(this, stats -> {
            if (stats == null) {
                return;
            }
            binding.tvVaultTotalBalance.setText(
                    CurrencyFormatter.formatCurrency(stats.getTotalVaultBalance()));
            binding.tvSavingsCurrentMonth.setText(
                    CurrencyFormatter.formatCurrency(stats.getCurrentMonthNet()));
            binding.tvSavingsPreviousMonth.setText(
                    CurrencyFormatter.formatCurrency(stats.getPreviousMonthNet()));
            binding.tvSavingsBadgePercent.setText(stats.getBadgeText());
            binding.tvSavingsTrendMessage.setText(stats.getTrendMessage());

            int badgeTextColor = ContextCompat.getColor(
                    this,
                    stats.isPositiveOrNeutral() ? R.color.hero_income_accent : R.color.hero_expense_accent);
            binding.tvSavingsBadgePercent.setTextColor(badgeTextColor);
        });

        viewModel.getEntries().observe(this, list -> {
            adapter.submitList(list);
            binding.tvEmptySavings.setVisibility(
                    (list == null || list.isEmpty()) ? View.VISIBLE : View.GONE);
        });

        viewModel.getStatus().observe(this, state -> {
            if (state == null) {
                return;
            }
            binding.pbSavingsLoading.setVisibility(
                    state.getStatus() == ResourceState.Status.LOADING ? View.VISIBLE : View.GONE);

            if (state.getStatus() == ResourceState.Status.SUCCESS) {
                if (state.getMessage() != null) {
                    Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_SHORT).show();
                }
                if ("SAVED".equals(state.getData())) {
                    clearForm();
                }
            } else if (state.getStatus() == ResourceState.Status.ERROR && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void clearForm() {
        suppressLiveValidation = true;
        binding.etSavingsAmount.setText("");
        binding.etSavingsNote.setText("");
        binding.tilSavingsAmount.setError(null);
        binding.tilSavingsNote.setError(null);
        suppressLiveValidation = false;
    }

    private void confirmDeleteEntry(SavingsEntry entry) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_confirm_delete_title)
                .setMessage("¿Eliminar este registro (" + entry.getNote() + ") de tu bóveda de ahorros?")
                .setPositiveButton(R.string.action_delete, (d, w) ->
                        viewModel.deleteEntry(entry.getId(), currentUserId))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    private String getTextSafe(CharSequence text) {
        return text != null ? text.toString() : "";
    }
}
