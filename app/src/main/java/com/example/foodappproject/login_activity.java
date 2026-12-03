package com.example.foodappproject;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.Locale;

public class login_activity extends AppCompatActivity {

    private EditText edtEmail;
    private EditText edtPassword;
    private TextView btnToggleLoginPassword;
    private CheckBox cbRememberEmail;
    private TextView tvLoginError;
    private ProgressBar progressLogin;
    private Button btnLogin;
    private Button btnRegister;

    private boolean isLoginPasswordVisible = false;
    private boolean isSubmitting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        AuthSessionManager.purgeLegacyPlaintextPasswords(this);

        edtEmail = findViewById(R.id.edtLoginEmail);
        edtPassword = findViewById(R.id.edtLoginPassword);
        btnToggleLoginPassword = findViewById(R.id.btnToggleLoginPassword);
        cbRememberEmail = findViewById(R.id.cbRememberEmail);
        tvLoginError = findViewById(R.id.tvLoginError);
        progressLogin = findViewById(R.id.progressLogin);
        btnLogin = findViewById(R.id.btnLogin);
        btnRegister = findViewById(R.id.btnRegisterDialog);

        // Chỉ khôi phục email đã ghi nhớ, tuyệt đối không lưu hay tự điền mật khẩu
        boolean rememberEnabled = AuthSessionManager.isRememberEmailEnabled(this);
        cbRememberEmail.setChecked(rememberEnabled);
        if (rememberEnabled) {
            String rememberedEmail = AuthSessionManager.getRememberedEmail(this);
            if (!rememberedEmail.isEmpty()) {
                edtEmail.setText(rememberedEmail);
                edtEmail.setSelection(rememberedEmail.length());
            }
        }
        edtPassword.setText("");

        btnToggleLoginPassword.setOnClickListener(v -> {
            isLoginPasswordVisible = !isLoginPasswordVisible;
            applyPasswordVisibility(edtPassword, btnToggleLoginPassword, isLoginPasswordVisible);
        });

        edtPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });

        btnLogin.setOnClickListener(v -> attemptLogin());
        btnRegister.setOnClickListener(v -> showRegisterDialog());

        // Nếu thiết bị đang có token phiên hợp lệ, xác minh lại với backend để tự vào đúng màn hình
        if (AuthSessionManager.hasServerToken(this)) {
            resumeExistingSession();
        }
    }

    private void resumeExistingSession() {
        setLoginLoading(true, "Đang kiểm tra phiên đăng nhập...");
        FoodDataManager.verifySessionWithServer(this, new FoodDataManager.AuthCallback() {
            @Override
            public void onSuccess(String role, String message) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoginLoading(false, null);
                    navigateByRole(role);
                });
            }

            @Override
            public void onError(String message, boolean isNetworkError) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoginLoading(false, null);
                    if (isNetworkError) {
                        showLoginError("Không thể kết nối máy chủ để khôi phục phiên. Vui lòng đăng nhập lại khi backend sẵn sàng.");
                    }
                });
            }
        });
    }

    private void attemptLogin() {
        if (isSubmitting) return;

        clearLoginError();
        edtEmail.setError(null);
        edtPassword.setError(null);

        String email = edtEmail.getText().toString().trim();
        String password = edtPassword.getText().toString();

        String emailError = AuthValidator.validateEmail(email, true);
        if (emailError != null) {
            edtEmail.setError(emailError);
            edtEmail.requestFocus();
            showLoginError(emailError);
            return;
        }

        String passError = AuthValidator.validateLoginPassword(password);
        if (passError != null) {
            edtPassword.setError(passError);
            edtPassword.requestFocus();
            showLoginError(passError);
            return;
        }

        boolean rememberEmail = cbRememberEmail.isChecked();
        setLoginLoading(true, "Đang đăng nhập...");

        FoodDataManager.loginWithServer(this, email, password, rememberEmail, new FoodDataManager.AuthCallback() {
            @Override
            public void onSuccess(String role, String message) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoginLoading(false, null);
                    Toast.makeText(login_activity.this, message, Toast.LENGTH_SHORT).show();
                    navigateByRole(role);
                });
            }

            @Override
            public void onError(String message, boolean isNetworkError) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setLoginLoading(false, null);
                    showLoginError(message);
                    if (!isNetworkError) {
                        edtPassword.setError(message);
                        edtPassword.requestFocus();
                    }
                });
            }
        });
    }

    private void navigateByRole(String role) {
        Class<?> target = AuthSessionManager.ROLE_ADMIN.equalsIgnoreCase(role)
                ? admin_activity.class
                : home_activity.class;
        Intent intent = new Intent(login_activity.this, target);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoginLoading(boolean loading, String buttonLabel) {
        isSubmitting = loading;
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnRegister.setEnabled(!loading);
        edtEmail.setEnabled(!loading);
        edtPassword.setEnabled(!loading);
        cbRememberEmail.setEnabled(!loading);
        btnLogin.setText(loading && buttonLabel != null ? buttonLabel : "Đăng nhập");
    }

    private void showLoginError(String message) {
        tvLoginError.setText(message);
        tvLoginError.setVisibility(View.VISIBLE);
    }

    private void clearLoginError() {
        tvLoginError.setText("");
        tvLoginError.setVisibility(View.GONE);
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

    private int dp(int val) {
        return (int) (val * getResources().getDisplayMetrics().density);
    }

    private void showRegisterDialog() {
        if (isSubmitting) return;

        ScrollView scrollView = new ScrollView(this);
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(12), dp(20), dp(8));
        scrollView.addView(layout);

        EditText inputName = createDialogInput("Họ và tên khách hàng *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        layout.addView(inputName);

        EditText inputEmail = createDialogInput("Email đăng nhập *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        layout.addView(inputEmail);

        EditText inputPhone = createDialogInput("Số điện thoại (tùy chọn, 9-15 số)", InputType.TYPE_CLASS_PHONE);
        layout.addView(inputPhone);

        EditText inputPass = createDialogInput("Mật khẩu (tối thiểu 6 ký tự) *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(inputPass);

        EditText inputConfirmPass = createDialogInput("Xác nhận mật khẩu *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        layout.addView(inputConfirmPass);

        CheckBox cbShowRegPass = new CheckBox(this);
        cbShowRegPass.setText("Hiện mật khẩu");
        cbShowRegPass.setTextColor(Color.parseColor("#1B5E20"));
        cbShowRegPass.setOnCheckedChangeListener((buttonView, isChecked) -> {
            int type = isChecked
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            int pSel = inputPass.getSelectionEnd();
            int cSel = inputConfirmPass.getSelectionEnd();
            inputPass.setInputType(type);
            inputConfirmPass.setInputType(type);
            inputPass.setTypeface(Typeface.DEFAULT);
            inputConfirmPass.setTypeface(Typeface.DEFAULT);
            if (pSel >= 0) inputPass.setSelection(Math.min(pSel, inputPass.getText().length()));
            if (cSel >= 0) inputConfirmPass.setSelection(Math.min(cSel, inputConfirmPass.getText().length()));
        });
        layout.addView(cbShowRegPass);

        TextView tvRegError = new TextView(this);
        tvRegError.setTextColor(Color.parseColor("#B71C1C"));
        tvRegError.setBackgroundColor(Color.parseColor("#FFEBEE"));
        tvRegError.setPadding(dp(10), dp(8), dp(10), dp(8));
        tvRegError.setTextSize(13f);
        tvRegError.setTypeface(null, Typeface.BOLD);
        tvRegError.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        errLp.topMargin = dp(8);
        tvRegError.setLayoutParams(errLp);
        layout.addView(tvRegError);

        ProgressBar regProgress = new ProgressBar(this);
        regProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        progLp.gravity = Gravity.CENTER_HORIZONTAL;
        progLp.topMargin = dp(8);
        regProgress.setLayoutParams(progLp);
        layout.addView(regProgress);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Đăng ký tài khoản mua hàng")
                .setView(scrollView)
                .setPositiveButton("Đăng ký", null)
                .setNegativeButton("Hủy", null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positiveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button negativeBtn = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            final boolean[] regSubmitting = {false};

            positiveBtn.setOnClickListener(v -> {
                if (regSubmitting[0]) return;

                tvRegError.setVisibility(View.GONE);
                inputName.setError(null);
                inputEmail.setError(null);
                inputPhone.setError(null);
                inputPass.setError(null);
                inputConfirmPass.setError(null);

                String name = inputName.getText().toString().trim();
                String email = inputEmail.getText().toString().trim();
                String phone = inputPhone.getText().toString().trim();
                String pass = inputPass.getText().toString();
                String confirm = inputConfirmPass.getText().toString();

                String nameErr = AuthValidator.validateFullName(name);
                if (nameErr != null) {
                    inputName.setError(nameErr);
                    inputName.requestFocus();
                    tvRegError.setText(nameErr);
                    tvRegError.setVisibility(View.VISIBLE);
                    return;
                }

                String emailErr = AuthValidator.validateEmail(email, false);
                if (emailErr != null) {
                    inputEmail.setError(emailErr);
                    inputEmail.requestFocus();
                    tvRegError.setText(emailErr);
                    tvRegError.setVisibility(View.VISIBLE);
                    return;
                }

                String phoneErr = AuthValidator.validatePhone(phone);
                if (phoneErr != null) {
                    inputPhone.setError(phoneErr);
                    inputPhone.requestFocus();
                    tvRegError.setText(phoneErr);
                    tvRegError.setVisibility(View.VISIBLE);
                    return;
                }

                String passErr = AuthValidator.validateNewPassword(pass);
                if (passErr != null) {
                    inputPass.setError(passErr);
                    inputPass.requestFocus();
                    tvRegError.setText(passErr);
                    tvRegError.setVisibility(View.VISIBLE);
                    return;
                }

                String confirmErr = AuthValidator.validateConfirmPassword(pass, confirm);
                if (confirmErr != null) {
                    inputConfirmPass.setError(confirmErr);
                    inputConfirmPass.requestFocus();
                    tvRegError.setText(confirmErr);
                    tvRegError.setVisibility(View.VISIBLE);
                    return;
                }

                regSubmitting[0] = true;
                regProgress.setVisibility(View.VISIBLE);
                positiveBtn.setEnabled(false);
                negativeBtn.setEnabled(false);
                positiveBtn.setText("Đang đăng ký...");
                dialog.setCancelable(false);

                FoodDataManager.registerWithServer(
                        login_activity.this,
                        name,
                        email,
                        phone,
                        pass,
                        cbRememberEmail.isChecked(),
                        new FoodDataManager.AuthCallback() {
                            @Override
                            public void onSuccess(String role, String message) {
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    regSubmitting[0] = false;
                                    if (dialog.isShowing()) dialog.dismiss();
                                    Toast.makeText(login_activity.this, message, Toast.LENGTH_SHORT).show();
                                    navigateByRole(role);
                                });
                            }

                            @Override
                            public void onError(String message, boolean isNetworkError) {
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    regSubmitting[0] = false;
                                    regProgress.setVisibility(View.GONE);
                                    positiveBtn.setEnabled(true);
                                    negativeBtn.setEnabled(true);
                                    positiveBtn.setText("Đăng ký");
                                    dialog.setCancelable(true);
                                    tvRegError.setText(message);
                                    tvRegError.setVisibility(View.VISIBLE);
                                    if (!isNetworkError && message != null && message.toLowerCase(Locale.ROOT).contains("email")) {
                                        inputEmail.setError(message);
                                        inputEmail.requestFocus();
                                    }
                                });
                            }
                        }
                );
            });
        });

        dialog.show();
    }

    private EditText createDialogInput(String hint, int inputType) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setInputType(inputType);
        input.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dp(8);
        input.setLayoutParams(lp);
        return input;
    }
}
