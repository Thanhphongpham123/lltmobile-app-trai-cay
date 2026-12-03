package com.example.foodappproject;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.ImageButton;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FoodDataManager {

    private static final String PREFS_FOOD = "FreshFruitShopPrefs_v3";
    private static final String KEY_ALL_FOODS = "all_fruits_catalog_json";
    private static final String KEY_CART = "cart_fruits_json";
    private static final String KEY_ORDERS = "orders_fruits_json";
    private static final String KEY_USERS_LIST = "registered_users_json";
    private static final String KEY_LAST_EMAIL = "last_login_email";

    private static final String KEY_STORE_NAME = "store_name";
    private static final String KEY_STORE_ADDRESS = "store_address";
    private static final String KEY_STORE_PHONE = "store_phone";
    private static final String KEY_DELIVERY_FEE = "store_delivery_fee";
    private static final String KEY_STORE_OPEN = "store_is_open";
    private static final String KEY_CURRENT_ROLE = "current_user_role";

    public interface AuthCallback {
        void onSuccess(String role, String message);
        void onError(String message, boolean isNetworkError);
    }

    public static void setCurrentRole(Context context, String role) {
        String safeRole = role == null ? AuthSessionManager.ROLE_NONE : role.trim().toUpperCase(Locale.ROOT);
        context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CURRENT_ROLE, safeRole)
                .apply();
        if (AuthSessionManager.ROLE_NONE.equals(safeRole)) {
            logoutSession(context);
        }
    }

    public static String getCurrentRole(Context context) {
        if (AuthSessionManager.isLoggedIn(context)) {
            return AuthSessionManager.getRole(context);
        }
        return AuthSessionManager.ROLE_NONE;
    }

    public static void logoutSession(Context context) {
        String token = AuthSessionManager.getToken(context);
        AuthSessionManager.clearSession(context);
        context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CURRENT_ROLE, AuthSessionManager.ROLE_NONE)
                .apply();
        if (token != null && !token.isEmpty()) {
            ApiClient.executeBackground(() -> ApiClient.requestDetailed("POST", "/auth/logout", new JSONObject(), token));
        }
    }

    public static class FoodItem {
        public String id;
        public String name;
        public String category;
        public int price;
        public String rating;
        public String description;
        public String emoji;

        public String imageUrl;

        public FoodItem(String id, String name, String category, int price, String rating, String description, String emoji) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.price = price;
            this.rating = rating;
            this.description = description;
            this.emoji = emoji;
        }
    }

    public static class CartItem {
        public FoodItem food;
        public int quantity;

        public CartItem(FoodItem food, int quantity) {
            this.food = food;
            this.quantity = quantity;
        }
    }

    public static class OrderRecord {
        public String orderId;
        public String dateTime;
        public String itemsSummary;
        public int totalPrice;
        public String address;
        public String status;

        public OrderRecord(String orderId, String dateTime, String itemsSummary, int totalPrice, String address, String status) {
            this.orderId = orderId;
            this.dateTime = dateTime;
            this.itemsSummary = itemsSummary;
            this.totalPrice = totalPrice;
            this.address = address;
            this.status = status;
        }
    }

    public static String formatCurrency(int amount) {
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        return nf.format(amount) + "đ";
    }

    private static List<FoodItem> getDefaultFoods() {
        List<FoodItem> list = new ArrayList<>();
        list.add(new FoodItem("fr1", "Hộp Xoài Cát Hòa Lộc Cắt Sẵn (400g)", "Hộp cắt sẵn", 45000, "4.9",
                "Xoài chín tới dẻo thơm hoặc xoài keo giòn chua ngọt, gọt vỏ cắt miếng sẵn, tặng kèm hũ muối tôm Tây Ninh & mắm đường.", "🥭"));
        list.add(new FoodItem("fr2", "Hộp Dưa Hấu Không Hạt Ướp Lạnh (450g)", "Hộp cắt sẵn", 35000, "4.9",
                "Dưa hấu đỏ mọng ngọt lịm, không hạt, cắt miếng vuông vừa ăn, ướp lạnh mát sảng khoái kèm nĩa và muối ớt.", "🍉"));
        list.add(new FoodItem("fr3", "Khay Trái Cây Nhiệt Đới Mix 5 Vị (600g)", "Mix thập cẩm", 75000, "5.0",
                "Kết hợp 5 loại trái cây tươi: Xoài keo, Dưa hấu, Dứa mật, Ổi nữ hoàng và Thanh long đỏ, kèm 2 loại muối chấm.", "🍍"));
        list.add(new FoodItem("fr4", "Hộp Dâu Tây Đà Lạt & Nho Xanh (350g)", "Mix thập cẩm", 69000, "4.9",
                "Dâu tây Đà Lạt mọng đỏ chua ngọt dịu nhẹ kết hợp nho xanh không hạt giòn tan, rửa sạch bằng nước lọc RO.", "🍓"));
        list.add(new FoodItem("fr5", "Hộp Kiwi Vàng & Táo Envy Cắt Sẵn (400g)", "Mix thập cẩm", 79000, "4.8",
                "Kiwi vàng New Zealand giàu Vitamin C mix cùng táo Envy Mỹ giòn ngọt, gọt sẵn đóng hộp tiện lợi.", "🥝"));
        list.add(new FoodItem("fr6", "Hộp Ổi Hồng & Mận An Phước Giòn Ngọt", "Hộp cắt sẵn", 35000, "4.8",
                "Ổi hồng nữ hoàng bỏ ruột giòn rụm cùng mận An Phước ngọt thanh, tặng kèm muối ớt xanh chấm cực cuốn.", "🍑"));
        list.add(new FoodItem("fr7", "Tô Trái Cây Dầm Sữa Chua Hy Lạp", "Trái cây dầm", 55000, "4.9",
                "Bơ sáp, dâu tây, xoài chín, chuối và thanh long dầm cùng sữa chua Hy Lạp sánh mịn, rắc hạt granola & hạnh nhân.", "🥑"));
        list.add(new FoodItem("fr8", "Trái Cây Tô Dầm Sữa Đặc Đá Tuyết", "Trái cây dầm", 45000, "4.8",
                "Đầy ắp 7 loại trái cây tươi theo mùa dầm sữa đặc, cốt dừa béo ngậy và trân châu trắng giòn dai.", "🍧"));
        list.add(new FoodItem("fr9", "Nước Ép Cam Tươi & Dứa Mật Nguyên Chất", "Nước ép tươi", 38000, "4.9",
                "Ép lạnh 100% từ cam vàng tươi và dứa mật nguyên chất, không đường hóa học, giữ trọn dưỡng chất.", "🍊"));
        return list;
    }

    public static List<FoodItem> getAllFoods(Context context) {

        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_ALL_FOODS, "");
        if (json.isEmpty()) {
            List<FoodItem> defaults = getDefaultFoods();
            saveAllFoods(context, defaults);
            return defaults;
        }
        List<FoodItem> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                FoodItem item = new FoodItem(
                        o.optString("id", "fr_" + i),
                        o.optString("name", "Hộp trái cây"),
                        o.optString("category", "Hộp cắt sẵn"),
                        o.optInt("price", 40000),
                        o.optString("rating", "4.9"),
                        o.optString("description", ""),
                        o.optString("emoji", "🍉")
                );
                item.imageUrl = o.optString("imageUrl", "");
                list.add(item);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public static void saveAllFoods(Context context, List<FoodItem> foods) {
        try {
            JSONArray arr = new JSONArray();
            for (FoodItem f : foods) {
                JSONObject o = new JSONObject();
                o.put("id", f.id);
                o.put("name", f.name);
                o.put("category", f.category);
                o.put("price", f.price);
                o.put("rating", f.rating);
                o.put("description", f.description);
                o.put("emoji", f.emoji);
                o.put("imageUrl", f.imageUrl);
                arr.put(o);
            }
            SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_ALL_FOODS, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    // Chỉ cập nhật bộ nhớ trên máy sau khi API xác nhận sản phẩm đã được lưu.
    static boolean publishFood(Context context, FoodItem item) {
        com.google.gson.Gson gson = new com.google.gson.Gson();
        try {
            JSONObject body = new JSONObject(gson.toJson(item));
            ApiClient.ApiResponse response = ApiClient.requestDetailed("POST", "/fruits", body, null);
            if (!response.isSuccess()) return false;
            JSONObject data = response.body.optJSONObject("data");
            if (data == null || !item.id.equals(data.optString("id"))) return false;
            if (item.imageUrl != null && !item.imageUrl.equals(data.optString("imageUrl"))) return false;
            FoodItem saved = gson.fromJson(data.toString(), FoodItem.class);
            List<FoodItem> foods = getAllFoods(context);
            foods.removeIf(food -> saved.id.equals(food.id));
            foods.add(0, saved);
            saveAllFoods(context, foods);
            return true;
        } catch (org.json.JSONException e) {
            return false;
        }
    }

    public static void updateFood(Context context, String id, String newName, String newCategory, int newPrice, String newDesc, String newEmoji) {
        List<FoodItem> foods = getAllFoods(context);
        for (FoodItem f : foods) {
            if (f.id.equals(id)) {
                f.name = newName;
                f.category = newCategory;
                f.price = newPrice;
                f.description = newDesc;
                if (newEmoji != null && !newEmoji.isEmpty()) {
                    f.emoji = newEmoji;
                }
                break;
            }
        }
        saveAllFoods(context, foods);

        try {
            JSONObject body = new JSONObject();
            body.put("name", newName);
            body.put("category", newCategory);
            body.put("price", newPrice);
            body.put("description", newDesc);
            body.put("emoji", newEmoji);
            ApiClient.requestAsync("PUT", "/fruits/" + ApiClient.encodePath(id), body);
        } catch (Exception ignored) {
        }
    }

    public static void deleteFood(Context context, String id) {
        List<FoodItem> foods = getAllFoods(context);
        for (int i = 0; i < foods.size(); i++) {
            if (foods.get(i).id.equals(id)) {
                foods.remove(i);
                break;
            }
        }
        saveAllFoods(context, foods);
        ApiClient.requestAsync("DELETE", "/fruits/" + ApiClient.encodePath(id), null);
    }

    public static List<CartItem> getCartItems(Context context) {
        List<CartItem> cart = new ArrayList<>();
        List<FoodItem> allFoods = getAllFoods(context);
        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        String cartJson = prefs.getString(KEY_CART, "");

        if (cartJson.isEmpty()) {
            if (allFoods.size() >= 3) {
                cart.add(new CartItem(allFoods.get(0), 1));
                cart.add(new CartItem(allFoods.get(2), 1));
                saveCartItems(context, cart);
            }
            return cart;
        }

        try {
            JSONArray arr = new JSONArray(cartJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String foodId = o.getString("id");
                int qty = o.getInt("qty");
                for (FoodItem f : allFoods) {
                    if (f.id.equals(foodId) && qty > 0) {
                        cart.add(new CartItem(f, qty));
                        break;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return cart;
    }

    public static void saveCartItems(Context context, List<CartItem> cart) {
        try {
            JSONArray arr = new JSONArray();
            for (CartItem item : cart) {
                if (item.quantity > 0) {
                    JSONObject o = new JSONObject();
                    o.put("id", item.food.id);
                    o.put("qty", item.quantity);
                    arr.put(o);
                }
            }
            SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_CART, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static void addToCart(Context context, FoodItem food, int addQty) {
        List<CartItem> cart = getCartItems(context);
        boolean found = false;
        for (CartItem item : cart) {
            if (item.food.id.equals(food.id)) {
                item.quantity += addQty;
                found = true;
                break;
            }
        }
        if (!found) {
            cart.add(new CartItem(food, addQty));
        }
        saveCartItems(context, cart);
    }

    public static int getCartTotalCount(Context context) {
        int count = 0;
        for (CartItem item : getCartItems(context)) {
            count += item.quantity;
        }
        return count;
    }

    public static int getCartSubtotal(Context context) {
        int total = 0;
        for (CartItem item : getCartItems(context)) {
            total += item.food.price * item.quantity;
        }
        return total;
    }

    public static void clearCart(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        prefs.edit().putString(KEY_CART, "[]").apply();
    }

    public static List<OrderRecord> getOrders(Context context) {
        ApiClient.requestAsync("GET", "/orders", null);

        List<OrderRecord> orders = new ArrayList<>();
        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_ORDERS, "");

        if (json.isEmpty()) {
            orders.add(new OrderRecord(
                    "#FR-2041",
                    "17/11/2026 - 15:20",
                    "1x Khay Trái Cây Nhiệt Đới Mix 5 Vị (600g)\n1x Tô Trái Cây Dầm Sữa Chua Hy Lạp",
                    145000,
                    "TP. Hồ Chí Minh",
                    "Đã thanh toán (QR)"
            ));
            orders.add(new OrderRecord(
                    "#FR-2035",
                    "16/11/2026 - 10:05",
                    "1x Hộp Dâu Tây Đà Lạt & Nho Xanh (350g)\n1x Hộp Xoài Cát Hòa Lộc Cắt Sẵn (400g)",
                    129000,
                    "TP. Hồ Chí Minh",
                    "Hoàn thành"
            ));
            saveOrders(context, orders);
            return orders;
        }

        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                orders.add(new OrderRecord(
                        o.optString("orderId"),
                        o.optString("dateTime"),
                        o.optString("itemsSummary"),
                        o.optInt("totalPrice"),
                        o.optString("address"),
                        o.optString("status")
                ));
            }
        } catch (Exception ignored) {
        }
        return orders;
    }

    public static void saveOrders(Context context, List<OrderRecord> orders) {
        try {
            JSONArray arr = new JSONArray();
            for (OrderRecord r : orders) {
                JSONObject o = new JSONObject();
                o.put("orderId", r.orderId);
                o.put("dateTime", r.dateTime);
                o.put("itemsSummary", r.itemsSummary);
                o.put("totalPrice", r.totalPrice);
                o.put("address", r.address);
                o.put("status", r.status);
                arr.put(o);
            }
            SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
            prefs.edit().putString(KEY_ORDERS, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static OrderRecord placeOrder(Context context, String address, String paymentStatus) {
        List<CartItem> cart = getCartItems(context);
        StringBuilder sb = new StringBuilder();
        int subtotal = 0;
        for (int i = 0; i < cart.size(); i++) {
            CartItem item = cart.get(i);
            if (i > 0) sb.append("\n");
            sb.append(item.quantity).append("x ").append(item.food.name);
            subtotal += item.food.price * item.quantity;
        }
        int total = subtotal + getDeliveryFee(context);
        String orderId = "#FR-" + (2042 + (int) (System.currentTimeMillis() % 7900));
        String dateTime = new SimpleDateFormat("dd/MM/yyyy - HH:mm", Locale.getDefault()).format(new Date());

        OrderRecord newOrder = new OrderRecord(orderId, dateTime, sb.toString(), total, address, paymentStatus);
        List<OrderRecord> orders = getOrders(context);
        orders.add(0, newOrder);
        saveOrders(context, orders);
        clearCart(context);

        try {
            JSONObject body = new JSONObject();
            body.put("orderId", orderId);
            body.put("dateTime", dateTime);
            JSONArray productIds = new JSONArray();
            for (CartItem item : cart) productIds.put(item.food.id);
            body.put("productIds", productIds);
            body.put("itemsSummary", sb.toString());
            body.put("totalPrice", total);
            body.put("address", address);
            body.put("status", paymentStatus);
            String buyerToken = AuthSessionManager.getToken(context);
            ApiClient.executeBackground(() -> ApiClient.requestDetailed("POST", "/orders", body, buyerToken));
        } catch (Exception ignored) {
        }

        return newOrder;
    }

    public static void updateOrderStatus(Context context, String orderId, String newStatus) {
        List<OrderRecord> orders = getOrders(context);
        for (OrderRecord o : orders) {
            if (o.orderId.equals(orderId)) {
                o.status = newStatus;
                break;
            }
        }
        saveOrders(context, orders);

        try {
            JSONObject body = new JSONObject();
            body.put("status", newStatus);
            ApiClient.requestAsync("PUT", "/orders/" + ApiClient.encodePath(orderId) + "/status", body);
        } catch (Exception ignored) {
        }
    }

    public static void deleteOrder(Context context, String orderId) {
        List<OrderRecord> orders = getOrders(context);
        for (int i = 0; i < orders.size(); i++) {
            if (orders.get(i).orderId.equals(orderId)) {
                orders.remove(i);
                break;
            }
        }
        saveOrders(context, orders);
        ApiClient.requestAsync("DELETE", "/orders/" + ApiClient.encodePath(orderId), null);
    }

    public static int getTotalRevenue(Context context) {
        int sum = 0;
        for (OrderRecord o : getOrders(context)) {
            if (!o.status.contains("Đã hủy")) {
                sum += o.totalPrice;
            }
        }
        return sum;
    }

    public static void syncOrdersFromServer(Context context, Runnable onUpdated) {
        new Thread(() -> {
            JSONObject res = ApiClient.requestSync("GET", "/orders", null);
            if (res != null && res.optBoolean("success", false)) {
                JSONArray arr = res.optJSONArray("data");
                if (arr != null) {
                    List<OrderRecord> synced = new ArrayList<>();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null) {
                            synced.add(new OrderRecord(
                                    o.optString("orderId"),
                                    o.optString("dateTime"),
                                    o.optString("itemsSummary"),
                                    o.optInt("totalPrice"),
                                    o.optString("address"),
                                    o.optString("status")
                            ));
                        }
                    }
                    saveOrders(context, synced);
                    if (onUpdated != null) {
                        onUpdated.run();
                    }
                }
            }
        }).start();
    }

    public static String getStoreName(Context context) {
        return context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .getString(KEY_STORE_NAME, "Quán Trái Cây Cắt Sẵn FreshCut");
    }

    public static String getStoreAddress(Context context) {
        return context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .getString(KEY_STORE_ADDRESS, "123 Nguyễn Văn Cừ, Quận 5, TP.HCM");
    }

    public static String getStorePhone(Context context) {
        return context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .getString(KEY_STORE_PHONE, "0352847621");
    }

    public static int getDeliveryFee(Context context) {
        return context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .getInt(KEY_DELIVERY_FEE, 15000);
    }

    public static boolean isStoreOpen(Context context) {
        return context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .getBoolean(KEY_STORE_OPEN, true);
    }

    public static void saveStoreSettings(Context context, String name, String address, String phone, int deliveryFee, boolean isOpen) {
        context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_STORE_NAME, name)
                .putString(KEY_STORE_ADDRESS, address)
                .putString(KEY_STORE_PHONE, phone)
                .putInt(KEY_DELIVERY_FEE, deliveryFee)
                .putBoolean(KEY_STORE_OPEN, isOpen)
                .apply();

        try {
            JSONObject body = new JSONObject();
            body.put("name", name);
            body.put("address", address);
            body.put("phone", phone);
            body.put("deliveryFee", deliveryFee);
            body.put("isOpen", isOpen);
            ApiClient.requestAsync("PUT", "/store", body);
        } catch (Exception ignored) {
        }
    }

    /**
     * Giữ chữ ký hàm cũ để không phá tương thích, nhưng tuyệt đối không lưu hoặc trả mật khẩu plaintext.
     */
    public static String getPassword(Context context) {
        AuthSessionManager.purgeLegacyPlaintextPasswords(context);
        return "";
    }

    public static SharedPreferences currentProfile(Context context) {
        String activeEmail = AuthSessionManager.getActiveEmail(context);
        String targetEmail = !activeEmail.isEmpty() ? activeEmail : getLastLoginEmail(context);
        return profileFor(context, targetEmail);
    }

    private static SharedPreferences profileFor(Context context, String loginEmail) {
        String account = AuthValidator.normalizeEmail(loginEmail);
        SharedPreferences profile = context.getSharedPreferences(
                profile_activity.PREFS_NAME + ":" + account, Context.MODE_PRIVATE);
        SharedPreferences legacy = context.getSharedPreferences(profile_activity.PREFS_NAME, Context.MODE_PRIVATE);
        if (!profile.contains(profile_activity.KEY_EMAIL)
                && loginEmail != null
                && loginEmail.equalsIgnoreCase(legacy.getString(profile_activity.KEY_EMAIL, ""))) {
            profile.edit()
                    .putString(profile_activity.KEY_NAME, legacy.getString(profile_activity.KEY_NAME, "Khách hàng"))
                    .putString(profile_activity.KEY_EMAIL, loginEmail)
                    .putString(profile_activity.KEY_PHONE, legacy.getString(profile_activity.KEY_PHONE, ""))
                    .putString(profile_activity.KEY_ADDRESS, legacy.getString(profile_activity.KEY_ADDRESS, ""))
                    .apply();
        }
        if ("buu@foodapp.vn".equals(account) && !profile.contains(profile_activity.KEY_NAME)) {
            SharedPreferences.Editor defaults = profile.edit()
                    .putString(profile_activity.KEY_NAME, "Phạm Ngọc Thành Phong");
            if (!profile.contains(profile_activity.KEY_EMAIL)) {
                defaults.putString(profile_activity.KEY_EMAIL, "buu@foodapp.vn");
            }
            if (!profile.contains(profile_activity.KEY_PHONE)) {
                defaults.putString(profile_activity.KEY_PHONE, "0352847621");
            }
            if (!profile.contains(profile_activity.KEY_ADDRESS)) {
                defaults.putString(profile_activity.KEY_ADDRESS, "TP. Hồ Chí Minh");
            }
            defaults.apply();
        }
        return profile;
    }

    private static void syncUserProfile(Context context, String email, String name, String phone, String address) {
        if (email == null || email.trim().isEmpty()) return;
        SharedPreferences profile = profileFor(context, email);
        SharedPreferences.Editor editor = profile.edit();
        if (!profile.contains(profile_activity.KEY_EMAIL)) {
            editor.putString(profile_activity.KEY_EMAIL, AuthValidator.normalizeEmail(email));
        }
        if (!profile.contains(profile_activity.KEY_NAME) && name != null && !name.trim().isEmpty()) {
            editor.putString(profile_activity.KEY_NAME, name.trim());
        }
        if (!profile.contains(profile_activity.KEY_PHONE) && phone != null && !phone.trim().isEmpty()) {
            editor.putString(profile_activity.KEY_PHONE, phone.trim());
        }
        if (!profile.contains(profile_activity.KEY_ADDRESS) && address != null && !address.trim().isEmpty()) {
            editor.putString(profile_activity.KEY_ADDRESS, address.trim());
        }
        editor.apply();
    }

    /**
     * Đăng nhập xác thực trực tiếp với REST API (/api/auth/login).
     * Chỉ cấp quyền ADMIN/CUSTOMER khi backend xác nhận thành công và cấp session token.
     */
    public static void loginWithServer(
            Context context,
            String email,
            String password,
            boolean rememberEmail,
            AuthCallback callback
    ) {
        Context appCtx = context.getApplicationContext();
        ApiClient.executeBackground(() -> {
            try {
                String loginEmail = AuthValidator.normalizeEmail(email);
                if ("admin".equals(loginEmail)) loginEmail = "admin@fruit.vn";
                ApiClient.ApiResponse res = FirebaseAccount.authenticate(loginEmail, password, null, null);
                if (res.networkError) {
                    callback.onError(res.getServerMessage("Không thể kết nối máy chủ."), true);
                    return;
                }
                if (!res.isSuccess() || res.body == null) {
                    callback.onError(res.getServerMessage("Email hoặc mật khẩu không chính xác!"), false);
                    return;
                }

                String token = res.body.optString("token", "");
                String role = res.body.optString("role", AuthSessionManager.ROLE_CUSTOMER);
                long expiresAt = res.body.optLong("expiresAt", 0L);
                JSONObject userObj = res.body.optJSONObject("user");
                String serverEmail = userObj != null
                        ? userObj.optString("email", res.body.optString("email", email))
                        : res.body.optString("email", email);
                String serverName = userObj != null
                        ? userObj.optString("name", res.body.optString("name", "Khách hàng"))
                        : res.body.optString("name", "Khách hàng");
                String serverPhone = userObj != null ? userObj.optString("phone", "") : "";
                String serverAddress = userObj != null ? userObj.optString("address", "") : "";

                if (token.isEmpty()) {
                    callback.onError("Phản hồi xác thực từ máy chủ không hợp lệ.", false);
                    return;
                }

                AuthSessionManager.saveSession(appCtx, token, serverEmail, role, expiresAt, rememberEmail);
                appCtx.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_CURRENT_ROLE, role)
                        .putString(KEY_LAST_EMAIL, AuthValidator.normalizeEmail(serverEmail))
                        .apply();
                syncUserProfile(appCtx, serverEmail, serverName, serverPhone, serverAddress);

                String okMsg = AuthSessionManager.ROLE_ADMIN.equalsIgnoreCase(role)
                        ? "Đăng nhập quyền Quản trị viên (Admin) thành công!"
                        : "Đăng nhập tài khoản mua hàng thành công!";
                callback.onSuccess(role, okMsg);
            } catch (Exception e) {
                callback.onError("Đã xảy ra lỗi khi đăng nhập. Vui lòng thử lại.", false);
            }
        });
    }

    /**
     * Kiểm tra lại phiên đăng nhập hiện có với máy chủ (/api/auth/me) khi mở lại ứng dụng.
     */
    public static void verifySessionWithServer(Context context, AuthCallback callback) {
        Context appCtx = context.getApplicationContext();
        String token = AuthSessionManager.getToken(appCtx);
        if (token.isEmpty() || !AuthSessionManager.isLoggedIn(appCtx)) {
            callback.onError("Chưa đăng nhập", false);
            return;
        }
        ApiClient.executeBackground(() -> {
            ApiClient.ApiResponse res = ApiClient.requestDetailed("GET", "/auth/me", null, token);
            if (res.networkError) {
                callback.onError("Không thể kết nối máy chủ để xác minh phiên đăng nhập.", true);
                return;
            }
            if (!res.isSuccess() || res.body == null) {
                AuthSessionManager.clearSession(appCtx);
                appCtx.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_CURRENT_ROLE, AuthSessionManager.ROLE_NONE)
                        .apply();
                callback.onError(res.getServerMessage("Phiên đăng nhập đã hết hạn."), false);
                return;
            }
            String serverRole = res.body.optString("role", AuthSessionManager.ROLE_CUSTOMER);
            long serverExpiresAt = res.body.optLong("expiresAt", AuthSessionManager.getExpiresAt(appCtx));
            JSONObject userObj = res.body.optJSONObject("user");
            String serverEmail = userObj != null ? userObj.optString("email", AuthSessionManager.getActiveEmail(appCtx))
                    : AuthSessionManager.getActiveEmail(appCtx);
            AuthSessionManager.saveSession(
                    appCtx,
                    token,
                    serverEmail,
                    serverRole,
                    serverExpiresAt,
                    AuthSessionManager.isRememberEmailEnabled(appCtx)
            );
            appCtx.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_CURRENT_ROLE, serverRole)
                    .putString(KEY_LAST_EMAIL, AuthValidator.normalizeEmail(serverEmail))
                    .apply();
            if (userObj != null) {
                syncUserProfile(
                        appCtx,
                        serverEmail,
                        userObj.optString("name", ""),
                        userObj.optString("phone", ""),
                        userObj.optString("address", "")
                );
            }
            callback.onSuccess(serverRole, "Phiên đăng nhập hợp lệ");
        });
    }

    /**
     * Đăng ký tài khoản khách hàng mới qua REST API (/api/auth/register).
     * Chỉ lưu phiên và hồ sơ khi máy chủ trả về thành công (HTTP 201).
     */
    public static void registerWithServer(
            Context context,
            String name,
            String email,
            String phone,
            String password,
            boolean rememberEmail,
            AuthCallback callback
    ) {
        Context appCtx = context.getApplicationContext();
        ApiClient.executeBackground(() -> {
            try {
                ApiClient.ApiResponse res = FirebaseAccount.authenticate(
                        AuthValidator.normalizeEmail(email), password, name.trim(), phone.trim());
                if (res.networkError) {
                    callback.onError(res.getServerMessage("Không thể kết nối máy chủ để đăng ký."), true);
                    return;
                }
                if (!res.isSuccess() || res.body == null) {
                    callback.onError(res.getServerMessage("Đăng ký tài khoản thất bại!"), false);
                    return;
                }

                String token = res.body.optString("token", "");
                String role = res.body.optString("role", AuthSessionManager.ROLE_CUSTOMER);
                long expiresAt = res.body.optLong("expiresAt", 0L);
                JSONObject userObj = res.body.optJSONObject("user");
                String serverEmail = userObj != null
                        ? userObj.optString("email", AuthValidator.normalizeEmail(email))
                        : AuthValidator.normalizeEmail(email);
                String serverName = userObj != null ? userObj.optString("name", name.trim()) : name.trim();
                String serverPhone = userObj != null ? userObj.optString("phone", phone.trim()) : phone.trim();

                AuthSessionManager.saveSession(appCtx, token, serverEmail, role, expiresAt, rememberEmail);
                appCtx.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_CURRENT_ROLE, role)
                        .putString(KEY_LAST_EMAIL, serverEmail)
                        .apply();
                SharedPreferences profile = profileFor(appCtx, serverEmail);
                profile.edit()
                        .putString(profile_activity.KEY_NAME, serverName)
                        .putString(profile_activity.KEY_EMAIL, serverEmail)
                        .putString(profile_activity.KEY_PHONE, serverPhone)
                        .putString(profile_activity.KEY_ADDRESS, "")
                        .apply();

                callback.onSuccess(role, "Đăng ký tài khoản " + serverEmail + " thành công!");
            } catch (Exception e) {
                callback.onError("Đã xảy ra lỗi khi đăng ký. Vui lòng thử lại.", false);
            }
        });
    }

    /**
     * Đổi mật khẩu tài khoản đang đăng nhập thông qua REST API (/api/auth/password) có xác thực Bearer Token
     * và xác minh mật khẩu hiện tại trên backend.
     */
    public static void changePasswordWithServer(
            Context context,
            String currentPassword,
            String newPassword,
            AuthCallback callback
    ) {
        Context appCtx = context.getApplicationContext();
        String token = AuthSessionManager.getToken(appCtx);
        if (!AuthSessionManager.isLoggedIn(appCtx) || token.isEmpty()) {
            callback.onError("Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại!", false);
            return;
        }
        ApiClient.executeBackground(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("currentPassword", currentPassword == null ? "" : currentPassword);
                body.put("newPassword", newPassword == null ? "" : newPassword);

                com.google.firebase.auth.FirebaseUser firebaseUser =
                        com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                ApiClient.ApiResponse res = firebaseUser != null && AuthSessionManager.getActiveEmail(appCtx).equalsIgnoreCase(firebaseUser.getEmail())
                        ? FirebaseAccount.changePassword(firebaseUser, currentPassword, newPassword)
                        : ApiClient.requestDetailed("PUT", "/auth/password", body, token);
                if (res.networkError) {
                    callback.onError(res.getServerMessage("Không thể kết nối máy chủ. Mật khẩu chưa được thay đổi."), true);
                    return;
                }
                if (!res.isSuccess() || res.body == null) {
                    if (res.statusCode == 401 && res.getServerMessage("").toLowerCase(Locale.ROOT).contains("phiên")) {
                        AuthSessionManager.clearSession(appCtx);
                    }
                    callback.onError(res.getServerMessage("Đổi mật khẩu thất bại!"), false);
                    return;
                }

                String newToken = res.body.optString("token", "");
                long expiresAt = res.body.optLong("expiresAt", 0L);
                if (!newToken.isEmpty()) {
                    AuthSessionManager.updateToken(appCtx, newToken, expiresAt);
                }
                AuthSessionManager.purgeLegacyPlaintextPasswords(appCtx);

                callback.onSuccess(
                        AuthSessionManager.getRole(appCtx),
                        res.getServerMessage("Đã đổi mật khẩu thành công!")
                );
            } catch (Exception e) {
                callback.onError("Đã xảy ra lỗi khi đổi mật khẩu. Vui lòng thử lại.", false);
            }
        });
    }

    public static void setPassword(Context context, String newPassword) {
        if (newPassword == null || newPassword.length() < AuthValidator.MIN_PASSWORD_LENGTH) return;
        String currentEmail = AuthSessionManager.getActiveEmail(context);
        if (currentEmail.isEmpty()) return;
        updateUserPasswordHashByEmail(context, currentEmail, PasswordSecurity.hashPassword(newPassword));
        AuthSessionManager.purgeLegacyPlaintextPasswords(context);
    }


    public static void registerAccount(Context context, String name, String email, String phone, String password) {
        String normalizedEmail = AuthValidator.normalizeEmail(email);
        if (normalizedEmail.isEmpty() || password == null || password.isEmpty()) return;

        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        String usersJson = prefs.getString(KEY_USERS_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(usersJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject existing = arr.getJSONObject(i);
                if (normalizedEmail.equalsIgnoreCase(existing.optString("email", ""))) {
                    // Không ghi đè tài khoản đã tồn tại
                    return;
                }
            }
            JSONObject userObj = new JSONObject();
            userObj.put("name", name == null ? "Khách hàng" : name.trim());
            userObj.put("email", normalizedEmail);
            userObj.put("phone", phone == null ? "" : phone.trim());
            userObj.put("passwordHash", PasswordSecurity.hashPassword(password));
            arr.put(userObj);

            prefs.edit()
                    .putString(KEY_USERS_LIST, arr.toString())
                    .putString(KEY_LAST_EMAIL, normalizedEmail)
                    .apply();
            AuthSessionManager.saveSession(context, "", normalizedEmail, AuthSessionManager.ROLE_CUSTOMER, 0L, true);
        } catch (Exception ignored) {
        }
    }


    public static boolean authenticateCustomer(Context context, String email, String password) {
        String normalizedEmail = AuthValidator.normalizeEmail(email);
        if (normalizedEmail.isEmpty() || password == null || password.isEmpty()) {
            return false;
        }

        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        String usersJson = prefs.getString(KEY_USERS_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(usersJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject u = arr.getJSONObject(i);
                if (normalizedEmail.equalsIgnoreCase(u.optString("email", ""))) {
                    String storedHash = u.optString("passwordHash", "");
                    boolean matched = !storedHash.isEmpty()
                            && PasswordSecurity.verifyPassword(password, storedHash);
                    if (!matched) {
                        return false;
                    }
                    syncUserProfile(
                            context,
                            normalizedEmail,
                            u.optString("name", "Khách hàng"),
                            u.optString("phone", ""),
                            ""
                    );
                    prefs.edit()
                            .putString(KEY_LAST_EMAIL, normalizedEmail)
                            .putString(KEY_CURRENT_ROLE, AuthSessionManager.ROLE_CUSTOMER)
                            .apply();
                    AuthSessionManager.saveSession(context, "", normalizedEmail, AuthSessionManager.ROLE_CUSTOMER, 0L, true);
                    return true;
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private static void updateUserPasswordHashByEmail(Context context, String email, String newHash) {
        String normalizedEmail = AuthValidator.normalizeEmail(email);
        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        String usersJson = prefs.getString(KEY_USERS_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(usersJson);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject u = arr.getJSONObject(i);
                if (normalizedEmail.equalsIgnoreCase(u.optString("email", ""))) {
                    u.remove("password");
                    u.put("passwordHash", newHash);
                }
            }
            prefs.edit().putString(KEY_USERS_LIST, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static String getLastLoginEmail(Context context) {
        String active = AuthSessionManager.getActiveEmail(context);
        if (!active.isEmpty()) {
            return active;
        }
        String remembered = AuthSessionManager.getRememberedEmail(context);
        if (!remembered.isEmpty()) {
            return remembered;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS_FOOD, Context.MODE_PRIVATE);
        return prefs.getString(KEY_LAST_EMAIL, "buu@foodapp.vn");
    }

    /**
     *không lưu và không tự động điền mật khẩu plaintext.
     */
    public static String getLastLoginPass(Context context) {
        AuthSessionManager.purgeLegacyPlaintextPasswords(context);
        return "";
    }

    public static void setupBottomNav(Activity activity, String activeTab) {
        ImageButton navHome = activity.findViewById(R.id.navHome);
        ImageButton navLock = activity.findViewById(R.id.navLock);
        ImageButton navAdd = activity.findViewById(R.id.navAdd);
        ImageButton navMoney = activity.findViewById(R.id.navMoney);
        ImageButton navProfile = activity.findViewById(R.id.navProfile);

        if (navHome != null) {
            navHome.setAlpha("home".equals(activeTab) ? 1.0f : 0.55f);
            navHome.setOnClickListener(v -> {
                if (!"home".equals(activeTab)) {
                    Intent i = new Intent(activity, home_activity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    activity.startActivity(i);
                    activity.overridePendingTransition(0, 0);
                }
            });
        }
        if (navLock != null) {
            navLock.setAlpha("lock".equals(activeTab) ? 1.0f : 0.55f);
            navLock.setOnClickListener(v -> {
                if (!"lock".equals(activeTab)) {
                    Intent i = new Intent(activity, change_password_activity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    activity.startActivity(i);
                    activity.overridePendingTransition(0, 0);
                }
            });
        }
        if (navAdd != null) {
            navAdd.setOnClickListener(v -> {
                Intent i = new Intent(activity, history_activity.class);
                activity.startActivity(i);
            });
        }
        if (navMoney != null) {
            navMoney.setAlpha("cart".equals(activeTab) ? 1.0f : 0.55f);
            navMoney.setOnClickListener(v -> {
                if (!"cart".equals(activeTab)) {
                    Intent i = new Intent(activity, cart_activity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    activity.startActivity(i);
                    activity.overridePendingTransition(0, 0);
                }
            });
        }
        if (navProfile != null) {
            navProfile.setAlpha("profile".equals(activeTab) ? 1.0f : 0.55f);
            navProfile.setOnClickListener(v -> {
                if (!"profile".equals(activeTab)) {
                    Intent i = new Intent(activity, profile_activity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    activity.startActivity(i);
                    activity.overridePendingTransition(0, 0);
                }
            });
        }
    }
}
