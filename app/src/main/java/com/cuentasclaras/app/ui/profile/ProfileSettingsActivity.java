package com.cuentasclaras.app.ui.profile;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.cuentasclaras.app.R;
import com.cuentasclaras.app.data.local.ThemePreferences;
import com.cuentasclaras.app.data.repository.AuthRepository;
import com.cuentasclaras.app.databinding.ActivityProfileSettingsBinding;
import com.cuentasclaras.app.ui.auth.LoginActivity;
import com.cuentasclaras.app.ui.common.BaseSensorThemeActivity;
import com.cuentasclaras.app.ui.common.ResourceState;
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
 * recorte circular, guardado interno y ruta en SQLite), sensor de luminosidad, correo y cierre de sesión.
 */
public class ProfileSettingsActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_USER_EMAIL = "extra_user_email";
    public static final String EXTRA_CURRENT_BALANCE = "extra_current_balance";

    private ActivityProfileSettingsBinding binding;
    private ProfileViewModel viewModel;
    private ThemePreferences themePreferences;
    private AuthRepository authRepository;

    private Uri pendingCameraUri;
    private double receivedBalance = 0.0;
    private String receivedEmail = "";
    private boolean updatingSwitchesProgrammatically = false;
    private boolean suppressLiveValidation = false;

    // Launcher para solicitar permiso CAMERA en tiempo de ejecución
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

        FirebaseUser user = authRepository.getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        receivedEmail = getIntent().getStringExtra(EXTRA_USER_EMAIL);
        if (receivedEmail == null || receivedEmail.isEmpty()) {
            receivedEmail = user.getEmail() != null ? user.getEmail() : "";
        }
        receivedBalance = getIntent().getDoubleExtra(EXTRA_CURRENT_BALANCE, 0.0);

        binding.toolbarProfile.setNavigationOnClickListener(v -> finish());
        binding.tvProfileEmail.setText(receivedEmail);
        binding.tvProfileBalanceSummary.setText(
                "Saldo actual: " + CurrencyFormatter.formatCurrency(receivedBalance));

        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        setupThemeSwitches();
        setupListeners();
        observeViewModel();

        viewModel.loadProfile(user.getUid(), user.getDisplayName(), receivedEmail);
    }

    private void setupThemeSwitches() {
        boolean hasSensor = lightSensorThemeManager != null && lightSensorThemeManager.hasLightSensor();
        updatingSwitchesProgrammatically = true;

        if (!hasSensor) {
            // Manejo seguro en dispositivos/emuladores sin sensor de luminosidad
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
