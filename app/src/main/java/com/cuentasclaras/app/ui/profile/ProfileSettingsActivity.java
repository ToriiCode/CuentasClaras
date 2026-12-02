package com.cuentasclaras.app.ui.profile;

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
import com.cuentasclaras.app.data.local.BankDetectorPreferences;
import com.cuentasclaras.app.data.local.ThemePreferences;
import com.cuentasclaras.app.data.local.model.Transaction;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.data.repository.TransactionRepository;
import com.cuentasclaras.app.databinding.ActivityProfileSettingsBinding;
import com.cuentasclaras.app.ui.auth.LoginActivity;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.common.ResourceState;
import com.cuentasclaras.app.util.BankNotificationParser;
import com.cuentasclaras.app.util.BankNotificationSimulator;
import com.cuentasclaras.app.util.CurrencyFormatter;
import com.cuentasclaras.app.util.ImageUtils;
import com.cuentasclaras.app.util.InputValidator;
import com.cuentasclaras.app.util.LightSensorThemeManager;
import com.cuentasclaras.app.util.LiveValidationWatcher;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

import java.util.Locale;

/**
 * Pantalla de Perfil y Ajustes.
 * Gestiona la foto de perfil (Cámara con FileProvider + permiso CAMERA, Galería/Photo Picker,
 * recorte circular, guardado interno y ruta en SQLite), sensor de luminosidad, detector local
 * de notificaciones bancarias (NotificationListenerService), correo y cierre de sesión.
 */
public class ProfileSettingsActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_USER_EMAIL = "extra_user_email";
    public static final String EXTRA_CURRENT_BALANCE = "extra_current_balance";

    private ActivityProfileSettingsBinding binding;
    private ProfileViewModel viewModel;
    private ThemePreferences themePreferences;
    private BankDetectorPreferences bankDetectorPreferences;
    private TransactionRepository transactionRepository;
    private AuthRepository authRepository;
    private FirebaseUser currentUser;

    private Uri pendingCameraUri;
    private double receivedBalance = 0.0;
    private String receivedEmail = "";
    private boolean updatingSwitchesProgrammatically = false;
    private boolean suppressLiveValidation = false;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    launchCameraCapture();
                } else {
                    Snackbar.make(binding.getRoot(),
                            "Permiso de cámara denegado. Puedes elegir una foto desde la galería.",
                            Snackbar.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String> postNotificationsPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    runRandomBankNotificationDemo());

    // Intent implícito #1: Tomar foto con cámara mediante FileProvider
    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && pendingCameraUri != null) {
                    viewModel.updatePhoto(pendingCameraUri);
                } else {
                    Snackbar.make(binding.getRoot(),
                            "Captura de foto cancelada.",
                            Snackbar.LENGTH_SHORT).show();
                }
            });

    // Intent implícito #2a: Photo Picker moderno (Android 13+)
    private final ActivityResultLauncher<PickVisualMediaRequest> photoPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    viewModel.updatePhoto(uri);
                }
            });

    // Intent implícito #2b: ACTION_PICK clásico para dispositivos API 24-32
    private final ActivityResultLauncher<Intent> legacyGalleryLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    Uri selectedUri = result.getData().getData();
                    if (selectedUri != null) {
                        viewModel.updatePhoto(selectedUri);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProfileSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        authRepository = new AuthRepository();
        themePreferences = new ThemePreferences(this);
        bankDetectorPreferences = new BankDetectorPreferences(this);
        transactionRepository = new TransactionRepository(this);

        currentUser = authRepository.getCurrentUser();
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
        binding.tvProfileBalanceSummary.setText(
                "Saldo actual: " + CurrencyFormatter.formatCurrency(receivedBalance));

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
        updatingSwitchesProgrammatically = true;

        if (!hasSensor) {
            themePreferences.setAutoLightSensorEnabled(false);
            binding.swAutoLightTheme.setChecked(false);
            binding.swAutoLightTheme.setEnabled(false);
            binding.tvLightSensorStatus.setText(
                    "Este dispositivo no cuenta con sensor de luminosidad (Sensor.TYPE_LIGHT). Usa el modo manual.");
        } else {
            boolean autoEnabled = themePreferences.isAutoLightSensorEnabled();
            binding.swAutoLightTheme.setChecked(autoEnabled);
            binding.swAutoLightTheme.setEnabled(true);
            binding.tvLightSensorStatus.setText(String.format(Locale.getDefault(),
                    "Sensor activo: oscuro < %.0f lx · claro > %.0f lx (histéresis anti-parpadeo).",
                    LightSensorThemeManager.DARK_THRESHOLD_LUX,
                    LightSensorThemeManager.LIGHT_THRESHOLD_LUX));

            lightSensorThemeManager.setOnLuxReadingListener(lux -> runOnUiThread(() ->
                    binding.tvLightSensorStatus.setText(String.format(Locale.getDefault(),
                            "Luz ambiente: %.1f lx (oscuro < %.0f lx · claro > %.0f lx)",
                            lux,
                            LightSensorThemeManager.DARK_THRESHOLD_LUX,
                            LightSensorThemeManager.LIGHT_THRESHOLD_LUX))));
        }

        binding.swManualDarkMode.setChecked(themePreferences.isDarkModeManual());
        binding.swManualDarkMode.setEnabled(!binding.swAutoLightTheme.isChecked());
        updatingSwitchesProgrammatically = false;

        binding.swAutoLightTheme.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitchesProgrammatically) {
                return;
            }
            themePreferences.setAutoLightSensorEnabled(isChecked);
            binding.swManualDarkMode.setEnabled(!isChecked);
            if (isChecked) {
                if (lightSensorThemeManager != null) {
                    lightSensorThemeManager.start();
                }
            } else {
                if (lightSensorThemeManager != null) {
                    lightSensorThemeManager.stop();
                }
                themePreferences.applySavedManualThemeIfNeeded();
            }
            Snackbar.make(binding.getRoot(),
                    isChecked ? "Modo automático por luz ambiente activado."
                            : "Modo automático desactivado.",
                    Snackbar.LENGTH_SHORT).show();
        });

        binding.swManualDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitchesProgrammatically) {
                return;
            }
            themePreferences.setDarkModeManual(isChecked);
            AppCompatDelegate.setDefaultNightMode(
                    isChecked ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_NO);
        });
    }

    private void setupBankDetectorSection() {
        refreshBankDetectorUi();

        binding.swBankDetector.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitchesProgrammatically) {
                return;
            }
            if (isChecked && !BankDetectorPreferences.isNotificationAccessGranted(this)) {
                updatingSwitchesProgrammatically = true;
                binding.swBankDetector.setChecked(false);
                updatingSwitchesProgrammatically = false;

                Snackbar.make(binding.getRoot(),
                                "Primero concede el permiso oficial de lectura de notificaciones.",
                                Snackbar.LENGTH_LONG)
                        .setAction("Abrir Ajustes", v -> openNotificationAccessSettings())
                        .show();
                return;
            }
            bankDetectorPreferences.setDetectorEnabled(isChecked);
            Snackbar.make(binding.getRoot(),
                    isChecked ? "Detector automático de tarjetas activado (solo lectura local)."
                            : "Detector automático desactivado.",
                    Snackbar.LENGTH_SHORT).show();
        });

        binding.btnGrantNotificationAccess.setOnClickListener(v -> openNotificationAccessSettings());

        binding.btnSimulateBankNotification.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                postNotificationsPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else {
                runRandomBankNotificationDemo();
            }
        });
    }

    private void refreshBankDetectorUi() {
        boolean granted = BankDetectorPreferences.isNotificationAccessGranted(this);
        updatingSwitchesProgrammatically = true;
        if (granted) {
            binding.tvBankDetectorStatus.setText("Permiso concedido ✓ (Lectura activa)");
            binding.swBankDetector.setChecked(bankDetectorPreferences.isDetectorEnabled());
            binding.btnGrantNotificationAccess.setText("Administrar acceso a notificaciones");
        } else {
            bankDetectorPreferences.setDetectorEnabled(false);
            binding.tvBankDetectorStatus.setText("Sin permiso de acceso a notificaciones");
            binding.swBankDetector.setChecked(false);
            binding.btnGrantNotificationAccess.setText("Dar permiso de lectura de notificaciones");
        }
        updatingSwitchesProgrammatically = false;

        String lastDetected = bankDetectorPreferences.getLastDetectedSummary();
        if (InputValidator.isNotBlank(lastDetected)) {
            binding.tvLastDetectedBankTx.setText("Último detectado: " + lastDetected);
        } else {
            binding.tvLastDetectedBankTx.setText("Último movimiento detectado: ninguno aún");
        }
    }

    private void openNotificationAccessSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            startActivity(intent);
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(),
                    "No se pudo abrir la pantalla de Acceso a Notificaciones.",
                    Snackbar.LENGTH_LONG).show();
        }
    }

    /**
     * Genera una notificación bancaria aleatoria. Si el servicio NotificationListenerService
     * está habilitado y el permiso de notificaciones está activo, la captura en vivo por el canal real;
     * si no, ejecuta el mismo parser local y guarda el movimiento en SQLite para demostrarlo sin bloqueo.
     */
    private void runRandomBankNotificationDemo() {
        BankNotificationSimulator.SimulatedNotification demo = BankNotificationSimulator.generateRandom();
        boolean canPostNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;

        boolean realListenerReady = BankDetectorPreferences.isNotificationAccessGranted(this)
                && bankDetectorPreferences.isDetectorEnabled()
                && canPostNotif;

        if (realListenerReady && BankNotificationSimulator.postSystemNotification(this, demo)) {
            Snackbar.make(binding.getRoot(),
                    "Notificación real enviada (" + demo.getTitle() + "): capturando automáticamente...",
                    Snackbar.LENGTH_LONG).show();
            new Handler(Looper.getMainLooper()).postDelayed(this::refreshBankDetectorUi, 750L);
            return;
        }

        // Modo demostración directa (cuando aún no se concedió Acceso a Notificaciones)
        if (canPostNotif) {
            BankNotificationSimulator.postSystemNotification(this, demo);
        }

        BankNotificationParser.ParsedMovement parsed =
                BankNotificationParser.parse(demo.getTitle(), demo.getBody());
        if (parsed == null || currentUser == null) {
            Snackbar.make(binding.getRoot(),
                    "No se pudo interpretar la notificación de prueba.",
                    Snackbar.LENGTH_SHORT).show();
            return;
        }

        Transaction simulatedTx = new Transaction(
                0L,
                currentUser.getUid(),
                parsed.getType(),
                parsed.getAmount(),
                parsed.getCategory(),
                parsed.getDescription(),
                System.currentTimeMillis(),
                false,
                4.0f,
                0.0,
                0.0,
                false
        );

        transactionRepository.insert(simulatedTx, new TransactionRepository.DataCallback<Long>() {
            @Override
            public void onSuccess(Long id) {
                String sign = simulatedTx.isExpense() ? "-" : "+";
                String summary = sign + CurrencyFormatter.formatCurrency(simulatedTx.getAmount())
                        + " · " + simulatedTx.getDescription();
                bankDetectorPreferences.setLastDetectedSummary(summary);
                refreshBankDetectorUi();
                Snackbar.make(binding.getRoot(),
                        "Detectado y guardado en SQLite: " + summary,
                        Snackbar.LENGTH_LONG).show();
            }

            @Override
            public void onError(String message) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void setupListeners() {
        binding.btnTakePhoto.setOnClickListener(v -> requestCameraOrCapture());
        binding.btnPickGallery.setOnClickListener(v -> launchGalleryPicker());
        binding.btnDeletePhoto.setOnClickListener(v -> confirmDeletePhoto());

        binding.etProfileName.addTextChangedListener(new LiveValidationWatcher(text -> {
            if (!suppressLiveValidation) {
                validateProfileNameField(text);
            }
        }));

        binding.btnSaveProfile.setOnClickListener(v -> {
            String name = binding.etProfileName.getText() != null
                    ? binding.etProfileName.getText().toString() : "";
            if (!validateProfileNameField(name)) {
                return;
            }
            viewModel.saveDisplayName(name);
        });

        binding.btnSendEmail.setOnClickListener(v -> sendReportByEmail());

        binding.btnLogoutProfile.setOnClickListener(v -> {
            authRepository.logout();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }

    private boolean validateProfileNameField(String name) {
        if (!InputValidator.isNotBlank(name)) {
            binding.tilProfileName.setError("Campo obligatorio");
            return false;
        }
        if (name.trim().length() < 2) {
            binding.tilProfileName.setError("Ingresa al menos 2 caracteres");
            return false;
        }
        binding.tilProfileName.setError(null);
        return true;
    }

    private void observeViewModel() {
        viewModel.getProfile().observe(this, profile -> {
            if (profile == null) {
                return;
            }
            suppressLiveValidation = true;
            binding.etProfileName.setText(profile.getDisplayName());
            binding.tilProfileName.setError(null);
            suppressLiveValidation = false;

            Bitmap bitmap = ImageUtils.loadProfileBitmap(profile.getPhotoPath());
            if (bitmap != null) {
                binding.ivProfileAvatar.setImageBitmap(bitmap);
                binding.btnDeletePhoto.setVisibility(View.VISIBLE);
            } else {
                binding.ivProfileAvatar.setImageResource(R.drawable.ic_avatar_placeholder);
                binding.btnDeletePhoto.setVisibility(View.GONE);
            }
        });

        viewModel.getStatus().observe(this, state -> {
            if (state == null) {
                return;
            }
            binding.pbProfileLoading.setVisibility(
                    state.getStatus() == ResourceState.Status.LOADING ? View.VISIBLE : View.GONE);
            if (state.getStatus() == ResourceState.Status.SUCCESS && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_SHORT).show();
            } else if (state.getStatus() == ResourceState.Status.ERROR && state.getMessage() != null) {
                Snackbar.make(binding.getRoot(), state.getMessage(), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void requestCameraOrCapture() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCameraCapture();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCameraCapture() {
        try {
            pendingCameraUri = ImageUtils.createCameraImageUri(this);
            takePictureLauncher.launch(pendingCameraUri);
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(),
                    "No fue posible abrir la cámara: " + e.getMessage(),
                    Snackbar.LENGTH_LONG).show();
        }
    }

    private void launchGalleryPicker() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                photoPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
            } else {
                Intent pickIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                pickIntent.setType("image/*");
                legacyGalleryLauncher.launch(pickIntent);
            }
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(),
                    "No se pudo abrir la galería de imágenes.",
                    Snackbar.LENGTH_LONG).show();
        }
    }

    private void confirmDeletePhoto() {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar foto de perfil")
                .setMessage("¿Deseas eliminar tu foto de perfil guardada en el dispositivo?")
                .setPositiveButton(R.string.action_delete, (dialog, which) -> viewModel.deletePhoto())
                .setNegativeButton(R.string.action_cancel, null)
                .show();
    }

    /**
     * Intent implícito de correo electrónico (ACTION_SENDTO + mailto:) con resumen del saldo.
     */
    private void sendReportByEmail() {
        try {
            Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
            emailIntent.setData(Uri.parse("mailto:" + receivedEmail));
            emailIntent.putExtra(Intent.EXTRA_SUBJECT, "Resumen financiero - Cuentas Claras");
            emailIntent.putExtra(Intent.EXTRA_TEXT,
                    "Hola,\n\nAdjunto mi resumen rápido desde Cuentas Claras:\n"
                            + "• Cuenta: " + receivedEmail + "\n"
                            + "• Saldo actual: " + CurrencyFormatter.formatCurrency(receivedBalance) + "\n\n"
                            + "Enviado desde la app Cuentas Claras.");
            startActivity(Intent.createChooser(emailIntent, "Enviar correo con..."));
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(),
                    "No se encontró una aplicación de correo configurada.",
                    Snackbar.LENGTH_LONG).show();
        }
    }
}
