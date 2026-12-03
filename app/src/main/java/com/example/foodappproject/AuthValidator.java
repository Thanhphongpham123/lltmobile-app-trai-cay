package com.example.foodappproject;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Bộ kiểm tra hợp lệ dữ liệu đầu vào cho phân hệ Đăng nhập, Đăng ký và Đổi mật khẩu.
 * Tách riêng khỏi Android Framework để dễ bảo trì và chạy JUnit test trực tiếp.
 */
public final class AuthValidator {

    public static final int MIN_PASSWORD_LENGTH = 6;
    public static final int MAX_PASSWORD_LENGTH = 64;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^\\+?[0-9]{9,15}$");

    private AuthValidator() {}

    public static String normalizeEmail(String email) {
        if (email == null) return "";
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static String validateFullName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return "Vui lòng nhập họ và tên";
        }
        if (trimmed.length() < 2) {
            return "Họ và tên phải có ít nhất 2 ký tự";
        }
        if (trimmed.length() > 80) {
            return "Họ và tên quá dài (tối đa 80 ký tự)";
        }
        return null;
    }

    public static String validateEmail(String email, boolean allowAdminAlias) {
        String normalized = normalizeEmail(email);
        if (normalized.isEmpty()) {
            return "Vui lòng nhập email tài khoản";
        }
        if (allowAdminAlias && "admin".equals(normalized)) {
            return null;
        }
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            return "Email không đúng định dạng";
        }
        return null;
    }

    public static String validatePhone(String phone) {
        String trimmed = phone == null ? "" : phone.trim();
        if (trimmed.isEmpty()) {
            return null; // Cho phép bỏ trống nếu không bắt buộc
        }
        String digits = trimmed.replaceAll("[ .()\\-]", "");
        if (!PHONE_PATTERN.matcher(digits).matches()) {
            return "Số điện thoại không hợp lệ (9-15 chữ số)";
        }
        return null;
    }

    public static String validateLoginPassword(String password) {
        if (password == null || password.isEmpty()) {
            return "Vui lòng nhập mật khẩu";
        }
        return null;
    }

    public static String validateNewPassword(String password) {
        if (password == null || password.trim().isEmpty()) {
            return "Vui lòng nhập mật khẩu";
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            return "Mật khẩu phải có ít nhất " + MIN_PASSWORD_LENGTH + " ký tự";
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            return "Mật khẩu tối đa " + MAX_PASSWORD_LENGTH + " ký tự";
        }
        if (!password.equals(password.trim())) {
            return "Mật khẩu không được chứa khoảng trắng ở đầu hoặc cuối";
        }
        return null;
    }

    public static String validateConfirmPassword(String password, String confirmPassword) {
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            return "Vui lòng nhập lại mật khẩu để xác nhận";
        }
        if (!confirmPassword.equals(password)) {
            return "Mật khẩu xác nhận không khớp";
        }
        return null;
    }
}
