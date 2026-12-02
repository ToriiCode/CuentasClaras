package com.cuentasclaras.app.ui.transactions;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivityTransactionsBinding;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.ui.map.ExpenseMapActivity;
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.LiveValidationWatcher;
import com.cuentasclaras.app.util.LocationHelper;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

/**
 * Pantalla de Gastos e Ingresos (SQLite local, 100% funcional sin conexión).
 * Incluye formulario con RadioButton, Spinner, CheckBox, RatingBar, captura GPS en runtime
 * (FusedLocationProviderClient) y listado CRUD en RecyclerView.
 */
public class TransactionsActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_FILTER_TYPE = "extra_filter_type";
    public static final String EXTRA_OPEN_FORM = "extra_open_form";

    private static final String STATE_EDITING_ID = "state_editing_id";
    private static final String STATE_EDITING_DATE = "state_editing_date";
    private static final String STATE_LAT = "state_lat";
    private static final String STATE_LNG = "state_lng";
    private static final String STATE_HAS_LOC = "state_has_loc";

    private ActivityTransactionsBinding binding;
    private TransactionsViewModel viewModel;
    private TransactionAdapter adapter;
    private LocationHelper locationHelper;
    private String currentUserId;

    private long editingTransactionId = -1L;
    private long editingDateMillis = 0L;
    private double capturedLat = 0.0;
    private double capturedLng = 0.0;
    private boolean hasCapturedLocation = false;
    private boolean suppressLiveValidation = false;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fine = result.get(Manifest.permission.ACCESS_FINE_LOCATION);
                Boolean coarse = result.get(Manifest.permission.ACCESS_COARSE_LOCATION);
                if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                    captureCurrentGpsLocation();
                } else {
                    Snackbar.make(binding.getRoot(),
                            "Permiso de ubicación denegado. Puedes guardar el movimiento sin coordenadas.",
                            Snackbar.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityTransactionsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        FirebaseUser user = new AuthRepository().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }
        currentUserId = user.getUid();
        locationHelper = new LocationHelper(this);

        if (savedInstanceState != null) {
            editingTransactionId = savedInstanceState.getLong(STATE_EDITING_ID, -1L);
            editingDateMillis = savedInstanceState.getLong(STATE_EDITING_DATE, 0L);
            capturedLat = savedInstanceState.getDouble(STATE_LAT, 0.0);
            capturedLng = savedInstanceState.getDouble(STATE_LNG, 0.0);
            hasCapturedLocation = savedInstanceState.getBoolean(STATE_HAS_LOC, false);
        }

        setupToolbar();
        setupRecyclerView();
        setupLiveValidation();
        setupListeners();
        applyIntentExtras();

        viewModel = new ViewModelProvider(this).get(TransactionsViewModel.class);
        observeViewModel();
        viewModel.loadTransactions(currentUserId);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putLong(STATE_EDITING_ID, editingTransactionId);
        outState.putLong(STATE_EDITING_DATE, editingDateMillis);
        outState.putDouble(STATE_LAT, capturedLat);
        outState.putDouble(STATE_LNG, capturedLng);
        outState.putBoolean(STATE_HAS_LOC, hasCapturedLocation);
    }

    private void setupToolbar() {
        binding.toolbarTransactions.setNavigationOnClickListener(v -> finish());
    }

    private void applyIntentExtras() {
        String filterType = getIntent().getStringExtra(EXTRA_FILTER_TYPE);
        if (Transaction.TYPE_INCOME.equals(filterType)) {
            binding.rbIncome.setChecked(true);
        } else {
            binding.rbExpense.setChecked(true);
        }
        if (getIntent().getBooleanExtra(EXTRA_OPEN_FORM, false)) {
            binding.etAmount.requestFocus();
        }
        updateLocationLabel();
    }

    private void setupRecyclerView() {
        adapter = new TransactionAdapter(new TransactionAdapter.OnTransactionActionListener() {
            @Override
            public void onEdit(Transaction transaction) {
                populateFormForEdit(transaction);
            }

            @Override
            public void onDelete(Transaction transaction) {
                confirmDelete(transaction);
            }

            @Override
            public void onOpenOnMap(Transaction transaction) {
                openTransactionOnInternalMap(transaction);
            }
        });
        binding.rvTransactions.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTransactions.setAdapter(adapter);
    }

    private void setupLiveValidation() {
        binding.etAmount.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateAmountField(text);
            }
        }));
        binding.etDescription.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateDescriptionField(text);
            }
        }));
    }

    private boolean validateAmountField(String rawAmount) {
        if (!InputValidator.isNotBlank(rawAmount)) {
            binding.tilAmount.setError("Campo obligatorio");
            return false;
        }
        if (InputValidator.parsePositiveAmount(rawAmount) <= 0) {
            binding.tilAmount.setError("Ingresa un monto numérico mayor a 0");
            return false;
        }
        binding.tilAmount.setError(null);
        return true;
    }

    private boolean validateDescriptionField(String description) {
        if (!InputValidator.isNotBlank(description)) {
            binding.tilDescription.setError("Campo obligatorio");
            return false;
        }
        if (description.trim().length() < 2) {
            binding.tilDescription.setError("Escribe al menos 2 caracteres");
            return false;
        }
        binding.tilDescription.setError(null);
        return true;
    }

    private void setupListeners() {
        binding.btnSaveTransaction.setOnClickListener(v -> {
            String type = binding.rbExpense.isChecked()
                    ? Transaction.TYPE_EXPENSE
                    : Transaction.TYPE_INCOME;
            String rawAmount = binding.etAmount.getText() != null
                    ? binding.etAmount.getText().toString() : "";
            String description = binding.etDescription.getText() != null
                    ? binding.etDescription.getText().toString() : "";

            boolean amountOk = validateAmountField(rawAmount);
            boolean descOk = validateDescriptionField(description);
            if (!amountOk || !descOk) {
                return;
            }

            String category = binding.spCategory.getSelectedItem() != null
                    ? binding.spCategory.getSelectedItem().toString() : "Otros";
            boolean recurring = binding.cbRecurring.isChecked();
            float rating = binding.rbWorthIt.getRating();

            viewModel.saveTransaction(
                    editingTransactionId,
                    currentUserId,
                    type,
                    rawAmount,
                    category,
                    description,
                    recurring,
                    rating,
                    capturedLat,
                    capturedLng,
                    hasCapturedLocation,
                    editingDateMillis
            );
        });

        binding.btnCancelEdit.setOnClickListener(v -> resetForm());

        binding.btnCaptureLocation.setOnClickListener(v -> {
            if (LocationHelper.hasLocationPermission(this)) {
                captureCurrentGpsLocation();
            } else {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            }
        });
    }

    private void captureCurrentGpsLocation() {
        binding.tvLocationStatus.setText("Obteniendo coordenadas GPS...");
        locationHelper.fetchCurrentLocation(new LocationHelper.LocationCallback() {
            @Override
            public void onLocationResult(double latitude, double longitude) {
                capturedLat = latitude;
                capturedLng = longitude;
                hasCapturedLocation = true;
                updateLocationLabel();
                Snackbar.make(binding.getRoot(),
                        "Ubicación GPS capturada correctamente.",
                        Snackbar.LENGTH_SHORT).show();
            }

            @Override
            public void onLocationError(@NonNull String errorMessage) {
                updateLocationLabel();
                Snackbar.make(binding.getRoot(), errorMessage, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void observeViewModel() {
        viewModel.getTransactions().observe(this, list -> {
            adapter.submitList(list);
            binding.tvEmptyTransactions.setVisibility(
                    (list == null || list.isEmpty()) ? View.VISIBLE : View.GONE);
        });

        viewModel.getActionState().observe(this, state -> {
            if (state == null) {
                return;
            }
            binding.pbTransactions.setVisibility(
                    state.getStatus() == ResourceState.Status.LOADING ? View.VISIBLE : View.GONE);

            if (state.getStatus() == ResourceState.Status.SUCCESS) {
                if (state.getMessage() != null) {
                    Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_SHORT).show();
                }
                if ("CREATED".equals(state.getData()) || "UPDATED".equals(state.getData())) {
                    resetForm();
                }
            } else if (state.getStatus() == ResourceState.Status.ERROR && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void populateFormForEdit(Transaction tx) {
        suppressLiveValidation = true;
        editingTransactionId = tx.getId();
        editingDateMillis = tx.getDateMillis();
        binding.tvFormHeader.setText("Editar movimiento #" + tx.getId());
        if (tx.isExpense()) {
            binding.rbExpense.setChecked(true);
        } else {
            binding.rbIncome.setChecked(true);
        }
        binding.etAmount.setText(String.valueOf(tx.getAmount()));
        binding.etDescription.setText(tx.getDescription());
        binding.tilAmount.setError(null);
        binding.tilDescription.setError(null);
        selectCategoryInSpinner(tx.getCategory());
        binding.cbRecurring.setChecked(tx.isRecurring());
        binding.rbWorthIt.setRating(tx.getWorthItRating());

        capturedLat = tx.getLatitude();
        capturedLng = tx.getLongitude();
        hasCapturedLocation = tx.hasLocation();
        updateLocationLabel();

        binding.btnSaveTransaction.setText(R.string.btn_update_transaction);
        binding.btnCancelEdit.setVisibility(View.VISIBLE);
        suppressLiveValidation = false;
    }

    private void selectCategoryInSpinner(String category) {
        if (binding.spCategory.getAdapter() instanceof ArrayAdapter) {
            @SuppressWarnings("unchecked")
            ArrayAdapter<CharSequence> spinnerAdapter = (ArrayAdapter<CharSequence>) binding.spCategory.getAdapter();
            int pos = spinnerAdapter.getPosition(category);
            if (pos >= 0) {
                binding.spCategory.setSelection(pos);
            }
        }
    }

    private void resetForm() {
        suppressLiveValidation = true;
        editingTransactionId = -1L;
        editingDateMillis = 0L;
        binding.tvFormHeader.setText("Registrar movimiento");
        binding.rbExpense.setChecked(true);
        binding.etAmount.setText("");
        binding.etDescription.setText("");
        binding.tilAmount.setError(null);
        binding.tilDescription.setError(null);
        binding.spCategory.setSelection(0);
        binding.cbRecurring.setChecked(false);
        binding.rbWorthIt.setRating(4f);
        capturedLat = 0.0;
        capturedLng = 0.0;
        hasCapturedLocation = false;
        updateLocationLabel();
        binding.btnSaveTransaction.setText(R.string.btn_save_transaction);
        binding.btnCancelEdit.setVisibility(View.GONE);
        suppressLiveValidation = false;
    }

    private void updateLocationLabel() {
        if (hasCapturedLocation) {
            binding.tvLocationStatus.setText(String.format(
                    Locale.US, "GPS: %.5f, %.5f", capturedLat, capturedLng));
        } else {
            binding.tvLocationStatus.setText("Sin coordenadas GPS");
        }
    }

    private void confirmDelete(Transaction tx) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_confirm_delete_title)
                .setMessage("¿Deseas eliminar \"" + tx.getDescription() + "\" de tu historial local?")
                .setPositiveButton(R.string.action_delete, (dialog, which) ->
                        viewModel.deleteTransaction(tx.getId(), currentUserId))
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /**
     * Intent explícito con putExtra para abrir el mapa osmdroid centrado en un gasto específico.
     */
    private void openTransactionOnInternalMap(Transaction tx) {
        Intent intent = new Intent(this, ExpenseMapActivity.class);
        intent.putExtra(ExpenseMapActivity.EXTRA_FOCUS_LAT, tx.getLatitude());
        intent.putExtra(ExpenseMapActivity.EXTRA_FOCUS_LNG, tx.getLongitude());
        intent.putExtra(ExpenseMapActivity.EXTRA_FOCUS_TITLE, tx.getDescription());
        startActivity(intent);
    }
}
