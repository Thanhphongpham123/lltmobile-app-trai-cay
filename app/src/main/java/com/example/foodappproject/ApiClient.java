package com.example.foodappproject;

import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * REST API Client kết nối từ máy ảo Android tới Backend Server (http://10.0.2.2:3000/api).
 * Giữ nguyên đầy đủ các phương thức cũ (requestSync, requestAsync, encodePath)
 * và bổ sung requestDetailed hỗ trợ Bearer Token & phân biệt lỗi mạng với lỗi HTTP.
 */
public class ApiClient {

    private static final String TAG = "FreshCutAPI";
    // 10.0.2.2 là địa chỉ IP đặc biệt của máy ảo Android trỏ về localhost (127.0.0.1) của máy tính
    // Android Emulator: 10.0.2.2; real Android via adb reverse: 127.0.0.1.
    public static final String BASE_URL = resolveBaseUrl();

    private static String resolveBaseUrl() {
        if (!BuildConfig.FRESHCUT_API_URL.isEmpty()) return BuildConfig.FRESHCUT_API_URL;
        return isEmulator()
            ? "http://10.0.2.2:3000/api"
            : "http://127.0.0.1:3000/api";
    }

    private static boolean isEmulator() {
        String fingerprint = android.os.Build.FINGERPRINT.toLowerCase(java.util.Locale.ROOT);
        String model = android.os.Build.MODEL.toLowerCase(java.util.Locale.ROOT);
        String hardware = android.os.Build.HARDWARE.toLowerCase(java.util.Locale.ROOT);
        return fingerprint.startsWith("generic")
                || fingerprint.contains("emulator")
                || model.contains("sdk_gphone")
                || model.contains("emulator")
                || hardware.contains("ranchu")
                || hardware.contains("goldfish");
    }
    private static final ExecutorService executor = Executors.newCachedThreadPool();
    private static volatile String activeAuthToken = null;

    public static class ApiResponse {
        public final int statusCode;
        public final boolean networkError;
        public final JSONObject body;
        public final String errorMessage;

        public ApiResponse(int statusCode, boolean networkError, JSONObject body, String errorMessage) {
            this.statusCode = statusCode;
            this.networkError = networkError;
            this.body = body;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() {
            return !networkError
                    && statusCode >= 200
                    && statusCode < 300
                    && body != null
                    && body.optBoolean("success", false);
        }

        public String getServerMessage(String fallback) {
            if (body != null) {
                String msg = body.optString("message", "").trim();
                if (!msg.isEmpty()) return msg;
            }
            if (errorMessage != null && !errorMessage.trim().isEmpty()) {
                return errorMessage;
            }
            return fallback;
        }
    }

    public static void setAuthToken(String token) {
        activeAuthToken = (token == null || token.trim().isEmpty()) ? null : token.trim();
    }

    public static void executeBackground(Runnable task) {
        executor.execute(task);
    }

    public static JSONObject requestSync(String method, String endpoint, JSONObject body) {
        Future<JSONObject> future = executor.submit(() -> executeHttp(method, endpoint, body));
        try {
            return future.get(1500, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    public static void requestAsync(String method, String endpoint, JSONObject body) {
        executor.execute(() -> executeHttp(method, endpoint, body));
    }

    /**
     * Gọi REST API đồng bộ (nên gọi từ background thread), hỗ trợ Bearer Token
     * và trả về kết quả chi tiết kèm HTTP status code và trạng thái lỗi mạng.
     */
    public static ApiResponse requestDetailed(String method, String endpoint, JSONObject body, String bearerToken) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(BASE_URL + endpoint);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");

            String tokenToUse = (bearerToken != null && !bearerToken.trim().isEmpty())
                    ? bearerToken.trim()
                    : activeAuthToken;
            if (tokenToUse != null && !tokenToUse.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + tokenToUse);
            }

            if (body != null && ("POST".equals(method) || "PUT".equals(method))) {
                conn.setDoOutput(true);
                byte[] input = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(input, 0, input.length);
                }
            }

            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            String raw = readStream(is);
            JSONObject parsed = null;
            if (!raw.isEmpty()) {
                try {
                    parsed = new JSONObject(raw);
                } catch (Exception ignored) {
                }
            }
            Log.d(TAG, method + " " + endpoint + " -> HTTP " + code);
            String errMsg = parsed != null ? parsed.optString("message", "") : "";
            return new ApiResponse(code, false, parsed, errMsg);
        } catch (Exception e) {
            Log.d(TAG, "Network error (" + method + " " + endpoint + "): " + e.getMessage());
            return new ApiResponse(
                    0,
                    true,
                    null,
                    "Không thể kết nối máy chủ tại " + BASE_URL + ". Vui lòng kiểm tra backend và thử lại."
            );
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static JSONObject executeHttp(String method, String endpoint, JSONObject body) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(BASE_URL + endpoint);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(1200);
            conn.setReadTimeout(1200);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            conn.setRequestProperty("Accept", "application/json");
            if (activeAuthToken != null && !activeAuthToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + activeAuthToken);
            }

            if (body != null && ("POST".equals(method) || "PUT".equals(method))) {
                conn.setDoOutput(true);
                byte[] input = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(input, 0, input.length);
                }
            }

            int code = conn.getResponseCode();
            InputStream is = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
            if (is == null) return null;

            String raw = readStream(is);
            Log.d(TAG, method + " " + endpoint + " -> HTTP " + code);
            return new JSONObject(raw);
        } catch (Exception e) {
            Log.d(TAG, "Offline fallback (" + method + " " + endpoint + "): " + e.getMessage());
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
        } catch (Exception ignored) {
        }
        return sb.toString();
    }

    public static String encodePath(String segment) {
        try {
            return URLEncoder.encode(segment, "UTF-8");
        } catch (Exception e) {
            return segment;
        }
    }
}
