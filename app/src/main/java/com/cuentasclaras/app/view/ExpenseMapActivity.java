package com.cuentasclaras.app.view;

import android.Manifest;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;

import com.cuentasclaras.app.data.FirebaseManager;
import com.cuentasclaras.app.databinding.ActivityExpenseMapBinding;
import com.cuentasclaras.app.model.Transaction;
import com.cuentasclaras.app.util.FinanceUtils;
import com.cuentasclaras.app.util.LocationHelper;
import com.cuentasclaras.app.viewmodel.TransactionsViewModel;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.FirebaseUser;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.Marker;

import java.util.List;
import java.util.Locale;

/**
 * Mapa interactivo de gastos con osmdroid (OpenStreetMap sin API key) + GPS FusedLocationProvider.
 */
public class ExpenseMapActivity extends BaseSensorThemeActivity {

    public static final String EXTRA_FOCUS_LAT = "extra_focus_lat";
    public static final String EXTRA_FOCUS_LNG = "extra_focus_lng";
    public static final String EXTRA_FOCUS_TITLE = "extra_focus_title";

    private static final double DEFAULT_LAT = -33.4489;
    private static final double DEFAULT_LNG = -70.6693;

    private ActivityExpenseMapBinding binding;
    private TransactionsViewModel viewModel;
    private LocationHelper locationHelper;

    private double activeLat = DEFAULT_LAT;
    private double activeLng = DEFAULT_LNG;
    private String activeLabel = "Cuentas Claras";
    private boolean hasFocusFromIntent = false;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION))
                        || Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION))) {
                    centerOnUserLocation();
                } else {
                    Snackbar.make(binding.getRoot(),
                            "Permiso de ubicación denegado. Puedes seguir explorando el mapa.",
                            Snackbar.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().setUserAgentValue(getPackageName());

        binding = ActivityExpenseMapBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        FirebaseUser user = new FirebaseManager().getCurrentUser();
        if (user == null) {
            finish();
            return;
        }

        locationHelper = new LocationHelper(this);
        binding.toolbarMap.setNavigationOnClickListener(v -> finish());

        if (getIntent().hasExtra(EXTRA_FOCUS_LAT) && getIntent().hasExtra(EXTRA_FOCUS_LNG)) {
            activeLat = getIntent().getDoubleExtra(EXTRA_FOCUS_LAT, DEFAULT_LAT);
            activeLng = getIntent().getDoubleExtra(EXTRA_FOCUS_LNG, DEFAULT_LNG);
            String title = getIntent().getStringExtra(EXTRA_FOCUS_TITLE);
            if (title != null && !title.isEmpty()) activeLabel = title;
            hasFocusFromIntent = true;
        }

        binding.osmMapView.setTileSource(TileSourceFactory.MAPNIK);
        binding.osmMapView.setMultiTouchControls(true);
        binding.osmMapView.getController().setZoom(hasFocusFromIntent ? 16.0 : 12.5);
        binding.osmMapView.getController().setCenter(new GeoPoint(activeLat, activeLng));

        binding.btnMyLocation.setOnClickListener(v -> {
            if (LocationHelper.hasLocationPermission(this)) {
                centerOnUserLocation();
            } else {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            }
        });
        binding.btnOpenExternalMaps.setOnClickListener(v -> openInExternalMaps());

        viewModel = new ViewModelProvider(this).get(TransactionsViewModel.class);
        viewModel.getLocatedTransactions().observe(this, this::renderExpenseMarkers);
        viewModel.loadLocatedTransactions(user.getUid());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null) binding.osmMapView.onResume();
    }

    @Override
    protected void onPause() {
        if (binding != null) binding.osmMapView.onPause();
        super.onPause();
    }

    private void renderExpenseMarkers(List<Transaction> transactions) {
        binding.osmMapView.getOverlays().clear();
        if (transactions == null || transactions.isEmpty()) {
            binding.tvMapSummary.setText("Sin gastos con GPS aún. Captura ubicación al registrar un gasto.");
            binding.osmMapView.invalidate();
            return;
        }
        for (Transaction tx : transactions) {
            Marker marker = new Marker(binding.osmMapView);
            marker.setPosition(new GeoPoint(tx.getLatitude(), tx.getLongitude()));
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
            String sign = tx.isExpense() ? "-" : "+";
            marker.setTitle(tx.getDescription() + " (" + sign + FinanceUtils.formatCurrency(tx.getAmount()) + ")");
            marker.setSubDescription(tx.getCategory() + " · " + FinanceUtils.formatDate(tx.getDateMillis())
                    + String.format(Locale.getDefault(), " · %.0f/5 ★", tx.getWorthItRating()));
            marker.setOnMarkerClickListener((m, mv) -> {
                activeLat = tx.getLatitude();
                activeLng = tx.getLongitude();
                activeLabel = tx.getDescription();
                m.showInfoWindow();
                return true;
            });
            binding.osmMapView.getOverlays().add(marker);
        }
        if (!hasFocusFromIntent) {
            Transaction first = transactions.get(0);
            activeLat = first.getLatitude();
            activeLng = first.getLongitude();
            activeLabel = first.getDescription();
            binding.osmMapView.getController().setZoom(14.5);
            binding.osmMapView.getController().setCenter(new GeoPoint(activeLat, activeLng));
        }
        binding.tvMapSummary.setText("Mostrando " + transactions.size() + " movimiento(s) con ubicación GPS.");
        binding.osmMapView.invalidate();
    }

    private void centerOnUserLocation() {
        locationHelper.fetchCurrentLocation(new LocationHelper.LocationCallback() {
            @Override
            public void onLocationResult(double latitude, double longitude) {
                activeLat = latitude;
                activeLng = longitude;
                activeLabel = "Mi ubicación actual";
                GeoPoint userPoint = new GeoPoint(latitude, longitude);
                Marker myMarker = new Marker(binding.osmMapView);
                myMarker.setPosition(userPoint);
                myMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                myMarker.setTitle("Mi ubicación actual");
                binding.osmMapView.getOverlays().add(myMarker);
                binding.osmMapView.getController().animateTo(userPoint);
                binding.osmMapView.getController().setZoom(16.0);
                binding.osmMapView.invalidate();
            }

            @Override
            public void onLocationError(String errorMessage) {
                Snackbar.make(binding.getRoot(), errorMessage, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void openInExternalMaps() {
        try {
            String geoUri = String.format(Locale.US, "geo:%f,%f?q=%f,%f(%s)",
                    activeLat, activeLng, activeLat, activeLng, Uri.encode(activeLabel));
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri)));
        } catch (Exception e) {
            Snackbar.make(binding.getRoot(), "No hay aplicación de mapas instalada.", Snackbar.LENGTH_LONG).show();
        }
    }
}
