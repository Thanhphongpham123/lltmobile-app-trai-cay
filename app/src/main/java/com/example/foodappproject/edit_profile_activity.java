package com.example.foodappproject;

import android.content.SharedPreferences;
import android.content.Intent;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.gms.maps.model.LatLng;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class edit_profile_activity extends AppCompatActivity {

    private android.net.Uri pendingAvatar;
    private android.widget.ImageView avatar;
    private final androidx.activity.result.ActivityResultLauncher<String> pickAvatar =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    pendingAvatar = uri;
                    previewAvatar(uri);
                }
            });

    private void previewAvatar(Object model) {
        com.bumptech.glide.Glide.with(this).load(model).circleCrop().placeholder(R.drawable.user)
                .error(R.drawable.user).into(avatar);
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putParcelable(AddressMapActivity.PIN, pin);
        state.putString(AddressMapActivity.ADDRESS, pinnedAddress);
        if (pendingAvatar != null) state.putString("selected_avatar", pendingAvatar.toString());
    }

    private EditText edtAddress;
    private LatLng pin;
    private String pinnedAddress;
    private final ActivityResultLauncher<Intent> pickAddress = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                Intent data = result.getData();
                if (result.getResultCode() == RESULT_OK && data != null) {
                    pin = data.getParcelableExtra(AddressMapActivity.PIN);
                    pinnedAddress = data.getStringExtra(AddressMapActivity.ADDRESS);
                    edtAddress.setText(pinnedAddress);
                }
            });

    private EditText edtName;
    private EditText edtEmail;
    private EditText edtPhone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_edit_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        edtName = findViewById(R.id.edtName);
        edtAddress = findViewById(R.id.edtAddress);
        edtEmail = findViewById(R.id.edtEmail);
        edtPhone = findViewById(R.id.edtPhone);

        SharedPreferences prefs = FoodDataManager.currentProfile(this);
        edtName.setText(prefs.getString(profile_activity.KEY_NAME, ""));
        edtAddress.setText(prefs.getString(profile_activity.KEY_ADDRESS, ""));
        edtEmail.setText(prefs.getString(profile_activity.KEY_EMAIL, ""));
        edtPhone.setText(prefs.getString(profile_activity.KEY_PHONE, ""));

        if (savedInstanceState != null) {
            pin = savedInstanceState.getParcelable(AddressMapActivity.PIN);
            pinnedAddress = savedInstanceState.getString(AddressMapActivity.ADDRESS);
        } else if (prefs.contains("pin_lat") && prefs.contains("pin_lng")) {
            pin = new LatLng(Double.parseDouble(prefs.getString("pin_lat", "0")),
                    Double.parseDouble(prefs.getString("pin_lng", "0")));
            pinnedAddress = edtAddress.getText().toString();
        }
        Button mapButton = findViewById(R.id.pickAddress);
        mapButton.setOnClickListener(v -> {
            if (getString(R.string.maps_api_key).trim().isEmpty()) {
                Toast.makeText(this, "Chưa cấu hình Google Maps. Bạn có thể nhập địa chỉ trực tiếp.", Toast.LENGTH_LONG).show();
                return;
            }
            Intent intent = new Intent(this, AddressMapActivity.class);
            if (pin != null && edtAddress.getText().toString().trim().equals(pinnedAddress)) {
                intent.putExtra(AddressMapActivity.PIN, pin);
                intent.putExtra(AddressMapActivity.ADDRESS, pinnedAddress);
            }
            pickAddress.launch(intent);
        });

        ImageButton btnBack = findViewById(R.id.BackToProfile);
        btnBack.setOnClickListener(v -> finish());

        Button btnSave = findViewById(R.id.btnSaveProfile);
        avatar = findViewById(R.id.imgEditAvatar);
        if (savedInstanceState != null && savedInstanceState.containsKey("selected_avatar")) {
            pendingAvatar = android.net.Uri.parse(savedInstanceState.getString("selected_avatar"));
        }
        previewAvatar(pendingAvatar != null ? pendingAvatar : prefs.getString(profile_activity.KEY_AVATAR, null));
        android.widget.TextView change = findViewById(R.id.changeAvatar);
        change.setOnClickListener(v -> pickAvatar.launch("image/*"));
        avatar.setOnClickListener(v -> change.performClick());
        AvatarUpload upload = new androidx.lifecycle.ViewModelProvider(this).get(AvatarUpload.class);
        upload.state.observe(this, state -> {
            boolean busy = state == AvatarUpload.State.UPLOADING;
            btnSave.setEnabled(!busy);
            btnSave.setText(busy ? "Đang tải ảnh…" : "Lưu thông tin");
            change.setEnabled(!busy);
            avatar.setEnabled(!busy);
            edtName.setEnabled(!busy);
            edtEmail.setEnabled(!busy);
            edtPhone.setEnabled(!busy);
            edtAddress.setEnabled(!busy);
            mapButton.setEnabled(!busy);
            if (state == AvatarUpload.State.SAVED) {
                Toast.makeText(this, "Đã lưu hồ sơ và ảnh đại diện", Toast.LENGTH_SHORT).show();
                finish();
            } else if (state == AvatarUpload.State.FAILED) {
                Toast.makeText(this, "Tải ảnh thất bại. Kiểm tra kết nối hoặc chọn ảnh khác rồi thử lại.", Toast.LENGTH_LONG).show();
            }
        });
        btnSave.setOnClickListener(v -> {
            String name = edtName.getText().toString().trim();
            String address = edtAddress.getText().toString().trim();
            String email = edtEmail.getText().toString().trim();
            String phone = edtPhone.getText().toString().trim();

            if (name.isEmpty()) {
                edtName.setError("Vui lòng nhập họ tên");
                edtName.requestFocus();
                return;
            }
            if (!email.isEmpty() && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                edtEmail.setError("Email không đúng định dạng");
                edtEmail.requestFocus();
                return;
            }
            String phoneDigits = phone.replaceAll("[ .()-]", "");
            if (!phone.isEmpty() && !phoneDigits.matches("\\+?[0-9]{7,15}")) {
                edtPhone.setError("Số điện thoại không đúng định dạng");
                edtPhone.requestFocus();
                return;
            }

            SharedPreferences.Editor changes = prefs.edit()
                    .putString(profile_activity.KEY_NAME, name)
                    .putString(profile_activity.KEY_ADDRESS, address)
                    .putString(profile_activity.KEY_EMAIL, email)
                    .putString(profile_activity.KEY_PHONE, phone);

            // Lưu ghim cùng hồ sơ. Nếu nhập địa chỉ khác, xóa tọa độ cũ.
            if (pin != null && address.equals(pinnedAddress)) {
                changes.putString("pin_lat", Double.toString(pin.latitude));
                changes.putString("pin_lng", Double.toString(pin.longitude));
            } else {
                changes.remove("pin_lat").remove("pin_lng");
            }
            if (pendingAvatar != null) {
                if (getString(R.string.avatar_cloud_name).isEmpty() || getString(R.string.avatar_upload_preset).isEmpty()) {
                    Toast.makeText(this, "Chưa cấu hình Cloudinary để lưu ảnh.", Toast.LENGTH_LONG).show();
                    return;
                }
                upload.save(this, pendingAvatar, changes);
                return;
            }
            changes.apply();
            Toast.makeText(this, "Đã lưu thông tin hồ sơ!", Toast.LENGTH_SHORT).show();
            finish();
        });
    }
}
