package com.example.foodappproject;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import android.location.Address;
import android.location.Geocoder;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import com.google.android.gms.maps.model.Marker;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AddressMapActivity extends AppCompatActivity {
    static final String PIN = "delivery_pin";
    static final String ADDRESS = "delivery_address";
    private final ExecutorService lookup = Executors.newSingleThreadExecutor();
    private LatLng selected;
    private String address;
    private TextView label;
    private Button confirm;
    private GoogleMap map;
    private CancellationTokenSource pendingLocation;

    private final ActivityResultLauncher<String[]> askPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), permissions -> {
                if (hasLocationPermission()) locateMe();
                else showLocationMessage("Bạn vẫn có thể chạm bản đồ để chọn điểm giao hàng.");
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_address_map);
        label = findViewById(R.id.mapAddress);
        confirm = findViewById(R.id.useAddress);
        Bundle initial = state == null ? getIntent().getExtras() : state;
        if (initial != null) {
            selected = initial.getParcelable(PIN);
            address = initial.getString(ADDRESS);
        }
        SupportMapFragment fragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.addressMap);
        findViewById(R.id.currentLocation).setOnClickListener(v -> requestLocation());
        fragment.getMapAsync(readyMap -> {
            map = readyMap;
            LatLng center = selected == null ? new LatLng(10.7626, 106.6823) : selected;
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(center, selected == null ? 13 : 17));
            if (selected != null) showPin(map, selected, address);
            map.setOnMapClickListener(point -> {
                cancelLocation(); // Ưu tiên điểm người dùng vừa chọn.
                showPin(map, point, null);
            });
            map.setOnPoiClickListener(place -> {
                cancelLocation();
                showPin(map, place.latLng, place.name);
            });
            if (state == null) requestLocation();
        });
        confirm.setOnClickListener(v -> {
            if (address != null) finishWithAddress(address);
            else enterPlaceName();
        });
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocation() {
        if (map == null) return;
        if (hasLocationPermission()) locateMe();
        else askPermission.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION});
    }

    @SuppressLint("MissingPermission") // Quyền được kiểm tra ngay trước khi gọi Maps và LocationServices.
    private void locateMe() {
        if (map == null || !hasLocationPermission()) return;
        cancelLocation();
        map.setMyLocationEnabled(true);
        map.getUiSettings().setMyLocationButtonEnabled(false);
        CancellationTokenSource request = new CancellationTokenSource();
        pendingLocation = request;
        if (selected == null) label.setText("Đang tìm vị trí hiện tại…");
        LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, request.getToken())
                .addOnCompleteListener(task -> {
                    if (request != pendingLocation || isDestroyed() || isFinishing()) return;
                    pendingLocation = null;
                    if (!task.isSuccessful() || task.getResult() == null) {
                        showLocationMessage("Chưa lấy được vị trí. Hãy bật định vị hoặc chạm bản đồ để chọn.");
                        return;
                    }
                    LatLng point = new LatLng(task.getResult().getLatitude(), task.getResult().getLongitude());
                    map.moveCamera(CameraUpdateFactory.newLatLngZoom(point, 17));
                    showPin(map, point, null);
                });
    }

    private void showLocationMessage(String message) {
        if (selected == null) label.setText(message);
        else Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void cancelLocation() {
        if (pendingLocation != null) {
            pendingLocation.cancel();
            pendingLocation = null;
        }
    }

    private void showPin(GoogleMap map, LatLng point, String savedAddress) {
        selected = point;
        address = null;
        map.clear();
        Marker marker = map.addMarker(new MarkerOptions().position(point));
        confirm.setEnabled(false);
        confirm.setText("Dùng địa chỉ này");
        if (hasName(savedAddress)) {
            displayName(marker, savedAddress);
            return;
        }
        label.setText("Đang tìm địa chỉ…");
        lookup.execute(() -> {
            String result = findAddress(point);
            runOnUiThread(() -> {
                // Không để kết quả tra cứu cũ ghi đè tên ghim mới.
                if (isDestroyed() || isFinishing() || selected != point) return;
                if (result != null) displayName(marker, result);
                else {
                    label.setText("Chưa tìm thấy tên cho vị trí này.");
                    confirm.setText("Nhập tên hoặc địa chỉ");
                    confirm.setEnabled(true);
                }
            });
        });
    }

    private static boolean hasName(String text) {
        if (text == null || text.trim().isEmpty()) return false;
        // Hồ sơ phiên bản cũ có thể chứa cặp vĩ độ, kinh độ.
        return !text.trim().matches("[+-]?\\d+(?:\\.\\d+)?\\s*,\\s*[+-]?\\d+(?:\\.\\d+)?");
    }

    private void displayName(Marker marker, String name) {
        address = name.trim();
        label.setText(address);
        if (marker != null) {
            marker.setTitle(address);
            marker.showInfoWindow();
        }
        confirm.setEnabled(true);
    }

    private String findAddress(LatLng point) {
        try {
            Geocoder geocoder = new Geocoder(this, new Locale("vi", "VN"));
            List<Address> matches = geocoder.getFromLocation(point.latitude, point.longitude, 1);
            if (matches == null || matches.isEmpty()) return null;
            Address match = matches.get(0);
            String line = match.getAddressLine(0);
            if (hasName(line)) return line;
            java.util.Set<String> parts = new java.util.LinkedHashSet<>();
            for (String part : new String[] {match.getFeatureName(), match.getThoroughfare(),
                    match.getSubLocality(), match.getLocality(), match.getAdminArea()}) {
                if (hasName(part)) parts.add(part.trim());
            }
            if (!parts.isEmpty()) return android.text.TextUtils.join(", ", parts);
        } catch (IOException | UnsupportedOperationException ignored) {
            // Người dùng có thể tự nhập tên cho ghim khi dịch vụ địa chỉ không khả dụng.
        }
        return null;
    }

    private void enterPlaceName() {
        EditText input = new EditText(this);
        input.setHint("Tên địa điểm hoặc địa chỉ giao hàng");
        input.setSingleLine(true);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Địa chỉ của ghim").setView(input)
                .setNegativeButton("Hủy", null).setPositiveButton("Dùng địa chỉ này", null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (!hasName(name)) {
                input.setError("Vui lòng nhập tên địa điểm hoặc địa chỉ");
                return;
            }
            dialog.dismiss();
            finishWithAddress(name);
        });
    }

    private void finishWithAddress(String name) {
        setResult(RESULT_OK, new Intent().putExtra(PIN, selected).putExtra(ADDRESS, name));
        finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putParcelable(PIN, selected);
        state.putString(ADDRESS, address);
    }

    @Override
    protected void onDestroy() {
        cancelLocation();
        lookup.shutdownNow();
        super.onDestroy();
    }
}
