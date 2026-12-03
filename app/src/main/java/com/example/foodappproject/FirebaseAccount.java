package com.example.foodappproject;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import org.json.JSONObject;
import java.util.concurrent.ExecutionException;

// Các hàm này chạy trong luồng nền của FoodDataManager.
final class FirebaseAccount {
    private FirebaseAccount() {}

    static ApiClient.ApiResponse authenticate(String email, String password, String name, String phone)
            throws Exception {
        boolean register = name != null;
        JSONObject query = new JSONObject().put("email", email);
        ApiClient.ApiResponse provider = ApiClient.requestDetailed("POST", "/auth/provider", query, null);
        if (!provider.isSuccess()) return provider;
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if ("legacy".equals(provider.body.optString("provider"))) {
            if (register) return error("Email đã được đăng ký.");
            auth.signOut();
            return ApiClient.requestDetailed("POST", "/auth/login", query.put("password", password), null);
        }
        try {
            FirebaseUser user = register
                    ? Tasks.await(auth.createUserWithEmailAndPassword(email, password)).getUser()
                    : Tasks.await(auth.signInWithEmailAndPassword(email, password)).getUser();
            if (register) Tasks.await(user.updateProfile(new UserProfileChangeRequest.Builder()
                    .setDisplayName(name).build()));
            return exchange(user, phone, false);
        } catch (ExecutionException e) {
            return firebaseError(e);
        }
    }

    static ApiClient.ApiResponse changePassword(FirebaseUser user, String oldPassword, String newPassword)
            throws Exception {
        try {
            Tasks.await(user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), oldPassword)));
            Tasks.await(user.updatePassword(newPassword));
            return exchange(user, null, true);
        } catch (ExecutionException e) {
            return firebaseError(e);
        }
    }

    private static ApiClient.ApiResponse exchange(FirebaseUser user, String phone, boolean renew) throws Exception {
        String token = Tasks.await(user.getIdToken(true)).getToken();
        JSONObject body = new JSONObject().put("phone", phone).put("renewSessions", renew);
        return ApiClient.requestDetailed("POST", "/auth/firebase", body, token);
    }

    private static ApiClient.ApiResponse firebaseError(ExecutionException error) {
        Throwable cause = error.getCause();
        if (cause instanceof com.google.firebase.FirebaseNetworkException) {
            return new ApiClient.ApiResponse(0, true, null, "Không kết nối được Firebase. Kiểm tra mạng rồi thử lại.");
        }
        String code = cause instanceof FirebaseAuthException ? ((FirebaseAuthException) cause).getErrorCode() : "";
        switch (code) {
            case "ERROR_EMAIL_ALREADY_IN_USE": return error("Email đã được đăng ký.");
            case "ERROR_WEAK_PASSWORD": return error("Mật khẩu quá yếu.");
            case "ERROR_USER_DISABLED": return error("Tài khoản đã bị vô hiệu hóa.");
            case "ERROR_INVALID_CREDENTIAL":
            case "ERROR_USER_NOT_FOUND":
            case "ERROR_WRONG_PASSWORD": return error("Email hoặc mật khẩu không đúng.");
            default: return error("Firebase chưa xác thực được tài khoản. Vui lòng thử lại.");
        }
    }

    private static ApiClient.ApiResponse error(String message) {
        return new ApiClient.ApiResponse(400, false, null, message);
    }
}
