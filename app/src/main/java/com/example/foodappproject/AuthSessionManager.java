package com.example.foodappproject;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Quản lý phiên đăng nhập an toàn cho ứng dụng FreshCut.
 * - Lưu token phiên, email đang đăng nhập và vai trò (ADMIN / CUSTOMER / NONE).
 * - Chỉ ghi nhớ email (khi người dùng chọn), tuyệt đối KHÔNG lưu mật khẩu plaintext.
 */
public final class AuthSessionManager {

    private static final String PREFS_SESSION = "FreshCutAuthSession_v1";
    private static final String LEGACY_PREFS_FOOD = "FreshFruitShopPrefs_v3";

    private static final String KEY_TOKEN = "auth_token";
    private static final String KEY_EXPIRES_AT = "auth_expires_at";
    private static final String KEY_ACTIVE_EMAIL = "active_email";
    private static final String KEY_ROLE = "active_role";
    private static final String KEY_LOGGED_IN = "is_logged_in";
    private static final String KEY_REMEMBER_ENABLED = "remember_email_enabled";
    private static final String KEY_REMEMBERED_EMAIL = "remembered_email";

    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_NONE = "NONE";

    private AuthSessionManager() {}

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_SESSION, Context.MODE_PRIVATE);
    }

    /**
     * Xóa sạch các khóa lưu mật khẩu plaintext cũ (nếu còn sót từ phiên bản trước).
     */
    public static void purgeLegacyPlaintextPasswords(Context context) {
        context.getSharedPreferences(LEGACY_PREFS_FOOD, Context.MODE_PRIVATE)
                .edit()
                .remove("user_password")
                .remove("last_login_pass")
                .apply();
    }

    public static void saveSession(
            Context context,
            String token,
            String email,
            String role,
            long expiresAt,
            boolean rememberEmail
    ) {
        String normalizedEmail = AuthValidator.normalizeEmail(email);
        String safeRole = ROLE_ADMIN.equalsIgnoreCase(role)
                ? ROLE_ADMIN
                : (ROLE_CUSTOMER.equalsIgnoreCase(role) ? ROLE_CUSTOMER : ROLE_NONE);

        SharedPreferences.Editor editor = prefs(context).edit()
                .putString(KEY_TOKEN, token == null ? "" : token)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .putString(KEY_ACTIVE_EMAIL, normalizedEmail)
                .putString(KEY_ROLE, safeRole)
                .putBoolean(KEY_LOGGED_IN, !ROLE_NONE.equals(safeRole) && !normalizedEmail.isEmpty())
                .putBoolean(KEY_REMEMBER_ENABLED, rememberEmail);

        if (rememberEmail && !normalizedEmail.isEmpty()) {
            editor.putString(KEY_REMEMBERED_EMAIL, normalizedEmail);
        } else {
            editor.remove(KEY_REMEMBERED_EMAIL);
        }
        editor.apply();

        ApiClient.setAuthToken(token);
        purgeLegacyPlaintextPasswords(context);
    }

    public static void updateToken(Context context, String newToken, long expiresAt) {
        prefs(context).edit()
                .putString(KEY_TOKEN, newToken == null ? "" : newToken)
                .putLong(KEY_EXPIRES_AT, expiresAt)
                .apply();
        ApiClient.setAuthToken(newToken);
    }

    public static void clearSession(Context context) {
        SharedPreferences p = prefs(context);
        boolean keepEmail = p.getBoolean(KEY_REMEMBER_ENABLED, true);
        String remembered = keepEmail ? p.getString(KEY_REMEMBERED_EMAIL, "") : "";

        SharedPreferences.Editor editor = p.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_EXPIRES_AT)
                .remove(KEY_ACTIVE_EMAIL)
                .putString(KEY_ROLE, ROLE_NONE)
                .putBoolean(KEY_LOGGED_IN, false);

        if (keepEmail && !remembered.isEmpty()) {
            editor.putString(KEY_REMEMBERED_EMAIL, remembered);
        } else {
            editor.remove(KEY_REMEMBERED_EMAIL);
        }
        editor.apply();

        com.google.firebase.auth.FirebaseAuth.getInstance().signOut();
        ApiClient.setAuthToken(null);
        purgeLegacyPlaintextPasswords(context);
    }

    public static String getToken(Context context) {
        String token = prefs(context).getString(KEY_TOKEN, "");
        if (!token.isEmpty()) {
            ApiClient.setAuthToken(token);
        }
        return token;
    }

    public static String getActiveEmail(Context context) {
        return prefs(context).getString(KEY_ACTIVE_EMAIL, "");
    }

    public static long getExpiresAt(Context context) {
        return prefs(context).getLong(KEY_EXPIRES_AT, 0L);
    }

    public static String getRole(Context context) {
        if (!isLoggedIn(context)) {
            return ROLE_NONE;
        }
        return prefs(context).getString(KEY_ROLE, ROLE_NONE);
    }

    public static boolean isLoggedIn(Context context) {
        SharedPreferences p = prefs(context);
        if (!p.getBoolean(KEY_LOGGED_IN, false)) {
            return false;
        }
        String role = p.getString(KEY_ROLE, ROLE_NONE);
        String email = p.getString(KEY_ACTIVE_EMAIL, "");
        long expiresAt = p.getLong(KEY_EXPIRES_AT, 0L);
        if (ROLE_NONE.equals(role) || email.isEmpty()) {
            return false;
        }
        if (expiresAt > 0L && System.currentTimeMillis() > expiresAt) {
            clearSession(context);
            return false;
        }
        return true;
    }

    public static boolean hasServerToken(Context context) {
        return isLoggedIn(context) && !getToken(context).isEmpty();
    }

    public static boolean isAdmin(Context context) {
        return isLoggedIn(context) && ROLE_ADMIN.equals(getRole(context));
    }

    public static boolean isRememberEmailEnabled(Context context) {
        return prefs(context).getBoolean(KEY_REMEMBER_ENABLED, true);
    }

    public static String getRememberedEmail(Context context) {
        if (!isRememberEmailEnabled(context)) {
            return "";
        }
        return prefs(context).getString(KEY_REMEMBERED_EMAIL, "");
    }
}
