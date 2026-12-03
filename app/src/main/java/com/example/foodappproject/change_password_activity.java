package com.example.foodappproject;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.Locale;

public class change_password_activity extends AppCompatActivity {

    private TextView tvCurrentAccount;
    private EditText edtOld;
    private EditText edtNew;
    private EditText edtConfirm;
    private TextView btnToggleOld;
    private TextView btnToggleNew;
    private TextView btnToggleConfirm;
    private TextView tvStatus;
    private ProgressBar progressBar;
    private Button btnUpdate;

    private boolean oldVisible = false;
    private boolean newVisible = false;
    private boolean confirmVisible = false;
    private boolean isSubmitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_change_password);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvCurrentAccount = findViewById(R.id.tvCurrentAccount);
        edtOld = findViewById(R.id.edtOldPass);
        edtNew = findViewById(R.id.edtNewPass);
        edtConfirm = findViewById(R.id.edtConfirmPass);
        btnToggleOld = findViewById(R.id.btnToggleOldPass);
        btnToggleNew = findViewById(R.id.btnToggleNewPass);
        btnToggleConfirm = findViewById(R.id.btnToggleConfirmPass);
        tvStatus = findViewById(R.id.tvChangePassStatus);
        progressBar = findViewById(R.id.progressChangePass);
        btnUpdate = findViewById(R.id.btnUpdatePassword);

        if (!ensureAuthenticated()) {
            return;
        }

        btnToggleOld.setOnClickListener(v -> {
            oldVisible = !oldVisible;
            applyPasswordVisibility(edtOld, btnToggleOld, oldVisible);
        });
        btnToggleNew.setOnClickListener(v -> {
            newVisible = !newVisible;
            applyPasswordVisibility(edtNew, btnToggleNew, newVisible);
        });
        btnToggleConfirm.setOnClickListener(v -> {
            confirmVisible = !confirmVisible;
            applyPasswordVisibility(edtConfirm, btnToggleConfirm, confirmVisible);
        });

        edtConfirm.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptChangePassword();
                return true;
            }
            return false;
        });

        btnUpdate.setOnClickListener(v -> attemptChangePassword());

        FoodDataManager.setupBottomNav(this, "lock");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (ensureAuthenticated()) {
            String email = AuthSessionManager.getActiveEmail(this);
            tvCurrentAccount.setText("Tài khoản: " + email);
        }
    }

    private boolean ensureAuthenticated() {
        if (!AuthSessionManager.hasServerToken(this)) {
            Toast.makeText(this, "Vui lòng đăng nhập để đổi mật khẩu!", Toast.LENGTH_LONG).show();
            Intent intent = new Intent(this, login_activity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return false;
        }
        return true;
    }

    private void attemptChangePassword() {
        if (isSubmitting) return;
        if (!ensureAuthenticated()) return;

        clearStatus();
        edtOld.setError(null);
        edtNew.setError(null);
        edtConfirm.setError(null);

        String oldPass = edtOld.getText().toString();
        String newPass = edtNew.getText().toString();
        String confirmPass = edtConfirm.getText().toString();

        String oldErr = AuthValidator.validateLoginPassword(oldPass);
        if (oldErr != null) {
            String msg = "Vui lòng nhập mật khẩu hiện tại";
            edtOld.setError(msg);
            edtOld.requestFocus();
            showError(msg);
            return;
        }

        String newErr = AuthValidator.validateNewPassword(newPass);
        if (newErr != null) {
            edtNew.setError(newErr);
            edtNew.requestFocus();
            showError(newErr);
            return;
        }

        if (newPass.equals(oldPass)) {
            String msg = "Mật khẩu mới phải khác mật khẩu hiện tại";
            edtNew.setError(msg);
            edtNew.requestFocus();
            showError(msg);
            return;
        }

        String confirmErr = AuthValidator.validateConfirmPassword(newPass, confirmPass);
        if (confirmErr != null) {
            edtConfirm.setError(confirmErr);
            edtConfirm.requestFocus();
            showError(confirmErr);
            return;
        }

        setLoading(true);
        FoodDataManager.changePasswordWithServer(this, oldPass, newPass, new FoodDataManager.AuthCallback() {
            @Override
            public void onSuccess(String role, String message) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    edtOld.setText("");
                    edtNew.setText("");
                    edtConfirm.setText("");
                    showSuccess(message);
                    Toast.makeText(change_password_activity.this, message, Toast.LENGTH_LONG).show();
                });
            }

            @Override
            public void onError(String message, boolean isNetworkError) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoading(false);
                    showError(message);
                    if (!AuthSessionManager.hasServerToken(change_password_activity.this)) {
                        ensureAuthenticated();
                        return;
                    }
                    if (!isNetworkError && message != null && message.toLowerCase(Locale.ROOT).contains("hiện tại")) {
                        edtOld.setError(message);
                        edtOld.requestFocus();
                    }
                });
            }
        });
    }

    private void setLoading(boolean loading) {
        isSubmitting = loading;
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnUpdate.setEnabled(!loading);
        edtOld.setEnabled(!loading);
        edtNew.setEnabled(!loading);
        edtConfirm.setEnabled(!loading);
        btnUpdate.setText(loading ? "Đang cập nhật..." : "Cập Nhật Mật Khẩu");
    }

    private void showError(String message) {
        tvStatus.setText(message);
        tvStatus.setTextColor(Color.parseColor("#B71C1C"));
        tvStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
        tvStatus.setVisibility(View.VISIBLE);
    }

    private void showSuccess(String message) {
        tvStatus.setText(message);
        tvStatus.setTextColor(Color.parseColor("#1B5E20"));
        tvStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
        tvStatus.setVisibility(View.VISIBLE);
    }

    private void clearStatus() {
        tvStatus.setText("");
        tvStatus.setVisibility(View.GONE);
    }

    private void applyPasswordVisibility(EditText editText, TextView toggleView, boolean visible) {
        int selection = editText.getSelectionEnd();
        if (visible) {
            editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            toggleView.setText("Ẩn");
        } else {
            editText.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            toggleView.setText("Hiện");
        }
        editText.setTypeface(Typeface.DEFAULT);
        if (selection >= 0 && selection <= editText.getText().length()) {
            editText.setSelection(selection);
        }
    }
}
