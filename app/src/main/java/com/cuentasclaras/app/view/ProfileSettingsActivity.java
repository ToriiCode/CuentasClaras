package com.cuentasclaras.app.view;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.AppExecutors;
import com.cuentasclaras.app.data.AppPreferences;
import com.cuentasclaras.app.data.DatabaseHelper;
import com.cuentasclaras.app.data.FirebaseManager;
import com.cuentasclaras.app.databinding.ActivityProfileSettingsBinding;
import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.util.BankNotificationHelper;
import com.cuentasclaras.app.util.FinanceUtils;
import com.cuentasclaras.app.util.ImageUtils;
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.LightSensorThemeManager;
import com.cuentasclaras.app.viewmodel.ProfileViewModel;
import com.cuentasclaras.app.viewmodel.ResourceState;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

/**
 * Pantalla de Perfil y Ajustes: foto circular (cámara/galería), sensor de luminosidad,
 * detector local de notificaciones bancarias + simulador aleatorio, correo y cierre de sesión.
 */
public class ProfileSettingsActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_USER_EMAIL = "extra_user_email";
    public static final String EXTRA_CURRENT_BALANCE = "extra_current_balance";

    private ActivityProfileSettingsBinding binding;
    private ProfileViewModel viewModel;
    private AppPreferences appPreferences;
    private FirebaseManager firebase;
    private FirebaseUser currentUser;

    private Uri pendingCameraUri;
    private double receivedBalance = 0.0;
    private String receivedEmail = "";
    private boolean updatingSwitches = false;
    private boolean suppressLiveValidation = false;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) launchCameraCapture();
                else Snackbar.make(binding.getRoot(),
                        "Permiso de cámara denegado. Puedes elegir una foto de la galería.",
                        Snackbar.LENGTH_LONG).show();
            });

    private final ActivityResultLauncher<String> postNotifPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), g -> runRandomBankDemo());

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (ok && pendingCameraUri != null) viewModel.updatePhoto(pendingCameraUri);
                else Snackbar.make(binding.getRoot(), "Captura cancelada.", Snackbar.LENGTH_SHORT).show();
            });

    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) viewModel.updatePhoto(uri);
            });

    private final ActivityResultLauncher<Intent> legacyGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), res -> {
                if (res.getResultCode() == RESULT_OK && res.getData() != null && res.getData().getData() != null) {
                    viewModel.updatePhoto(res.getData().getData());
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        firebase = new FirebaseManager();
        appPreferences = new AppPreferences(this);
        currentUser = firebase.getCurrentUser();
        if (currentUser == null) {
            finish();
            return;
        }

        receivedEmail = getIntent().getStringExtra(EXTRA_USER_EMAIL);
        if (receivedEmail == null || receivedEmail.isEmpty()) {
            receivedEmail = currentUser.getEmail() != null ? currentUser.getEmail() : "";
        }
        receivedBalance = getIntent().getDoubleExtra(EXTRA_CURRENT_BALANCE, 0.0);

        binding.toolbarProfile.setNavigationOnClickListener(v -> finish());
        binding.tvProfileEmail.setText(receivedEmail);
        binding.tvProfileBalanceSummary.setText("Saldo actual: " + FinanceUtils.formatCurrency(receivedBalance));

        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        setupThemeSwitches();
        setupBankDetectorSection();
        setupListeners();
        observeViewModel();
        viewModel.loadProfile(currentUser.getUid(), currentUser.getDisplayName(), receivedEmail);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshBankDetectorUi();
    }

    private void setupThemeSwitches() {
        boolean hasSensor = lightSensorThemeManager != null && lightSensorThemeManager.hasLightSensor();
        updatingSwitches = true;

        if (!hasSensor) {
            appPreferences.setAutoLightSensorEnabled(false);
            binding.swAutoLightTheme.setChecked(false);
            binding.swAutoLightTheme.setEnabled(false);
            binding.tvLightSensorStatus.setText("Dispositivo sin sensor de luminosidad (Sensor.TYPE_LIGHT). Usa modo manual.");
        } else {
            binding.swAutoLightTheme.setChecked(appPreferences.isAutoLightSensorEnabled());
            binding.swAutoLightTheme.setEnabled(true);
            binding.tvLightSensorStatus.setText(String.format(Locale.getDefault(),
                    "Sensor activo: oscuro < %.0f lx · claro > %.0f lx (histéresis).",
                    LightSensorThemeManager.DARK_THRESHOLD_LUX, LightSensorThemeManager.LIGHT_THRESHOLD_LUX));
            lightSensorThemeManager.setOnLuxReadingListener(lux -> runOnUiThread(() ->
                    binding.tvLightSensorStatus.setText(String.format(Locale.getDefault(),
                            "Luz ambiente: %.1f lx (oscuro < %.0f lx · claro > %.0f lx)",
                            lux, LightSensorThemeManager.DARK_THRESHOLD_LUX, LightSensorThemeManager.LIGHT_THRESHOLD_LUX))));
        }

        binding.swManualDarkMode.setChecked(appPreferences.isDarkModeManual());
        binding.swManualDarkMode.setEnabled(!binding.swAutoLightTheme.isChecked());
        updatingSwitches = false;

        binding.swAutoLightTheme.setOnCheckedChangeListener((b, checked) -> {
            if (updatingSwitches) return;
            appPreferences.setAutoLightSensorEnabled(checked);
            binding.swManualDarkMode.setEnabled(!checked);
            if (checked) {
                if (lightSensorThemeManager != null) lightSensorThemeManager.start();
            } else {
                if (lightSensorThemeManager != null) lightSensorThemeManager.stop();
                appPreferences.applySavedManualThemeIfNeeded();
            }
        });

        binding.swManualDarkMode.setOnCheckedChangeListener((b, checked) -> {
            if (updatingSwitches) return;
            appPreferences.setDarkModeManual(checked);
            AppCompatDelegate.setDefaultNightMode(
                    checked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });
    }

    private void setupBankDetectorSection() {
        refreshBankDetectorUi();
        binding.swBankDetector.setOnCheckedChangeListener((b, checked) -> {
            if (updatingSwitches) return;
            if (checked && !AppPreferences.isNotificationAccessGranted(this)) {
                updatingSwitches = true;
                binding.swBankDetector.setChecked(false);
                updatingSwitches = false;
                Snackbar.make(binding.getRoot(), "Concede primero el acceso a notificaciones.", Snackbar.LENGTH_LONG)
                        .setAction("Abrir Ajustes", v -> openNotificationSettings()).show();
                return;
            }
            appPreferences.setBankDetectorEnabled(checked);
            Snackbar.make(binding.getRoot(),
                    checked ? "Detector de tarjetas activado (solo lectura local)." : "Detector desactivado.",
                    Snackbar.LENGTH_SHORT).show();
        });

        binding.btnGrantNotificationAccess.setOnClickListener(v -> openNotificationSettings());
        binding.btnSimulateBankNotification.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                postNotifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                runRandomBankDemo();
            }
        });
    }

    private void refreshBankDetectorUi() {
        boolean granted = AppPreferences.isNotificationAccessGranted(this);
        updatingSwitches = true;
        if (granted) {
            binding.tvBankDetectorStatus.setText("Permiso concedido ✓ (Lectura activa)");
            binding.swBankDetector.setChecked(appPreferences.isBankDetectorEnabled());
            binding.btnGrantNotificationAccess.setText("Administrar acceso a notificaciones");
        } else {
            appPreferences.setBankDetectorEnabled(false);
            binding.tvBankDetectorStatus.setText("Sin permiso de acceso a notificaciones");
            binding.swBankDetector.setChecked(false);
            binding.btnGrantNotificationAccess.setText("Dar permiso de lectura de notificaciones");
        }
        updatingSwitches = false;

        String last = appPreferences.getLastDetectedBankSummary();
        binding.tvLastDetectedBankTx.setText(InputValidator.isNotBlank(last)
                ? "Último detectado: " + last : "Último movimiento detectado: ninguno aún");
    }

    private void openNotificationSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(), "No se pudo abrir Ajustes de Notificaciones.", Snackbar.LENGTH_LONG).show();
        }
    }

    private void runRandomBankDemo() {
        BankNotificationHelper.SimulatedNotification demo = BankNotificationHelper.generateRandomDemo();
        boolean canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        boolean listenerReady = AppPreferences.isNotificationAccessGranted(this)
                && appPreferences.isBankDetectorEnabled() && canPost;

        if (listenerReady && BankNotificationHelper.postSystemDemoNotification(this, demo)) {
            Snackbar.make(binding.getRoot(),
                    "Notificación real enviada (" + demo.getTitle() + "): capturando...",
                    Snackbar.LENGTH_LONG).show();
            new Handler(Looper.getMainLooper()).postDelayed(this::refreshBankDetectorUi, 750L);
            return;
        }

        if (canPost) BankNotificationHelper.postSystemDemoNotification(this, demo);

        BankNotificationHelper.ParsedMovement parsed = BankNotificationHelper.parse(demo.getTitle(), demo.getBody());
        if (parsed == null || currentUser == null) return;

        Transaction simTx = new Transaction(0L, currentUser.getUid(), parsed.getType(), parsed.getAmount(),
                parsed.getCategory(), parsed.getDescription(), System.currentTimeMillis(),
                false, 4.0f, 0.0, 0.0, false);

        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                DatabaseHelper.getInstance(this).insertTransaction(simTx);
                String summary = (simTx.isExpense() ? "-" : "+")
                        + FinanceUtils.formatCurrency(simTx.getAmount()) + " · " + simTx.getDescription();
                appPreferences.setLastDetectedBankSummary(summary);
                AppExecutors.getInstance().mainThread().execute(() -> {
                    refreshBankDetectorUi();
                    Snackbar.make(binding.getRoot(), "Detectado y guardado: " + summary, Snackbar.LENGTH_LONG).show();
                });
            } catch (Exception e) {
                AppExecutors.getInstance().mainThread().execute(() ->
                        Snackbar.make(binding.getRoot(), "Error simulando: " + e.getMessage(), Snackbar.LENGTH_LONG).show());
            }
        });
    }

    private void setupListeners() {
        binding.btnTakePhoto.setOnClickListener(v -> {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                launchCameraCapture();
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
            }
        });
        binding.btnPickGallery.setOnClickListener(v -> launchGalleryPicker());
        binding.btnDeletePhoto.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Eliminar foto de perfil")
                .setMessage("¿Deseas eliminar tu foto de perfil guardada en el dispositivo?")
                .setPositiveButton(R.string.action_delete, (d, w) -> viewModel.deletePhoto())
                .setNegativeButton(R.string.action_cancel, null).show());

        binding.etProfileName.addTextChangedListener(InputValidator.watch(t -> {
            if (!suppressLiveValidation) validateProfileNameField(t);
        }));
        binding.btnSaveProfile.setOnClickListener(v -> {
            String name = binding.etProfileName.getText() != null ? binding.etProfileName.getText().toString() : "";
            if (validateProfileNameField(name)) viewModel.saveDisplayName(name);
        });
        binding.btnSendEmail.setOnClickListener(v -> sendReportByEmail());
        binding.btnLogoutProfile.setOnClickListener(v -> {
            firebase.logout();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private boolean validateProfileNameField(String name) {
        if (!InputValidator.isNotBlank(name)) { binding.tilProfileName.setError("Campo obligatorio"); return false; }
        if (name.trim().length() < 2) { binding.tilProfileName.setError("Ingresa al menos 2 caracteres"); return false; }
        binding.tilProfileName.setError(null);
        return true;
    }

    private void observeViewModel() {
        viewModel.getProfile().observe(this, profile -> {
            if (profile == null) return;
            suppressLiveValidation = true;
            binding.etProfileName.setText(profile.getDisplayName());
            binding.tilProfileName.setError(null);
            suppressLiveValidation = false;

            Bitmap bmp = ImageUtils.loadProfileBitmap(profile.getPhotoPath());
            if (bmp != null) {
                binding.ivProfileAvatar.setImageBitmap(bmp);
                binding.btnDeletePhoto.setVisibility(View.VISIBLE);
            } else {
                binding.ivProfileAvatar.setImageResource(R.drawable.ic_avatar_placeholder);
                binding.btnDeletePhoto.setVisibility(View.GONE);
            }
        });

        viewModel.getStatus().observe(this, state -> {
            if (state == null) return;
            binding.pbProfileLoading.setVisibility(
                    state.getStatus() == ResourceState.Status.LOADING ? View.VISIBLE : View.GONE);
            if ((state.getStatus() == ResourceState.Status.SUCCESS || state.getStatus() == ResourceState.Status.ERROR)
                    && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_SHORT).show();
            }
        });
    }

    private void launchCameraCapture() {
        try {
            pendingCameraUri = ImageUtils.createCameraImageUri(this);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(), "No se pudo abrir la cámara: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
        }
    }

    private void launchGalleryPicker() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
            } else {
                Intent pick = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                pick.setType("image/*");
                legacyGalleryLauncher.launch(pick);
            }
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(), "No se pudo abrir la galería.", Snackbar.LENGTH_LONG).show();
        }
    }

    private void sendReportByEmail() {
        try {
            Intent email = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + receivedEmail));
            email.putExtra(Intent.EXTRA_SUBJECT, "Resumen financiero - Cuentas Claras");
            email.putExtra(Intent.EXTRA_TEXT,
                    "Resumen rápido Cuentas Claras:\n• Cuenta: " + receivedEmail
                            + "\n• Saldo actual: " + FinanceUtils.formatCurrency(receivedBalance));
            startActivity(Intent.createChooser(email, "Enviar correo con..."));
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(), "No hay aplicación de correo configurada.", Snackbar.LENGTH_LONG).show();
        }
    }
}
