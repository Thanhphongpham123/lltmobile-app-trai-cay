package com.example.foodappproject;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

import java.text.Normalizer;
import java.util.LinkedHashMap;


import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class home_activity extends AppCompatActivity {

    private static final String STATE_CATEGORY = "selected_category";
    private static final String ALL_CATEGORIES = "";
    private final Map<String, String> categories = new LinkedHashMap<>();
    private List<FoodDataManager.FoodItem> foods;
    private String selectedCategory = ALL_CATEGORIES;
    private String searchQuery = "";

    private final FruitApi fruitApi = new Retrofit.Builder()
            .baseUrl(ApiClient.BASE_URL + "/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FruitApi.class);
    private Call<FruitApi.FruitResponse> fruitRequest;

    private TextView tvHomeGreeting;
    private Button btnTopCart;
    private LinearLayout llCategories;
    private ArrayAdapter<FoodDataManager.FoodItem> foodAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_home);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvHomeGreeting = findViewById(R.id.tvHomeGreeting);
        btnTopCart = findViewById(R.id.btnTopCart);
        llCategories = findViewById(R.id.llCategories);
        ListView list = findViewById(R.id.foodList);
        list.setEmptyView(findViewById(R.id.emptyFoodList));
        foodAdapter = new ArrayAdapter<FoodDataManager.FoodItem>(this, 0, new ArrayList<>()) {
            @Override
            public View getView(int position, View recycled, ViewGroup parent) {
                View row = recycled != null ? recycled
                        : getLayoutInflater().inflate(R.layout.row_shop_food, parent, false);
                bindFood(row, getItem(position));
                return row;
            }
        };
        list.setAdapter(foodAdapter);
        EditText edtSearch = findViewById(R.id.edtSearchFood);
        if (savedInstanceState != null) {
            selectedCategory = savedInstanceState.getString(STATE_CATEGORY, ALL_CATEGORIES);
        }

        btnTopCart.setOnClickListener(v -> startActivity(new Intent(home_activity.this, cart_activity.class)));

        edtSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = normalizeSearch(s.toString());
                if (foods != null) renderFoodList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        FoodDataManager.setupBottomNav(this, "home");
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_CATEGORY, selectedCategory);
    }

    @Override
    protected void onResume() {
        super.onResume();
        SharedPreferences prefs = FoodDataManager.currentProfile(this);
        String name = prefs.getString(profile_activity.KEY_NAME, profile_activity.DEFAULT_NAME);
        boolean isOpen = FoodDataManager.isStoreOpen(this);
        tvHomeGreeting.setText("Xin chào, " + name);
        TextView storeStatus = findViewById(R.id.tvStoreStatus);
        storeStatus.setText(isOpen ? "Đang mở cửa" : "Quầy tạm nghỉ");
        updateCartBadge();
        // Hiển thị dữ liệu trên máy ngay cả khi chưa có phản hồi từ server.
        showFoods(FoodDataManager.getAllFoods(this));
        lastCatalog = null;
        loadFoodsFromServer(true);
    }

    private final android.os.Handler refreshHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable refreshCatalog = () -> loadFoodsFromServer(false);
    private final com.google.gson.Gson catalogJson = new com.google.gson.Gson();
    private String lastCatalog;

    private void loadFoodsFromServer(boolean notifyOffline) {
        fruitRequest = fruitApi.getFruits();
        fruitRequest.enqueue(new Callback<FruitApi.FruitResponse>() {
            @Override
            public void onResponse(Call<FruitApi.FruitResponse> call, Response<FruitApi.FruitResponse> response) {
                if (call.isCanceled()) return;
                refreshHandler.postDelayed(refreshCatalog, 5000);
                FruitApi.FruitResponse body = response.body();
                if (!response.isSuccessful() || body == null || !body.success || body.data == null) {
                    if (notifyOffline) showOfflineNotice();
                    return;
                }
                for (FoodDataManager.FoodItem item : body.data) {
                    if (item == null || item.id == null || item.name == null || item.category == null) {
                        if (notifyOffline) showOfflineNotice();
                        return;
                    }
                }
                String snapshot = catalogJson.toJson(body.data);
                if (snapshot.equals(lastCatalog)) return;
                lastCatalog = snapshot;
                FoodDataManager.saveAllFoods(home_activity.this, body.data);
                showFoods(body.data);
            }

            @Override
            public void onFailure(Call<FruitApi.FruitResponse> call, Throwable error) {
                if (call.isCanceled()) return;
                if (notifyOffline) showOfflineNotice();
                refreshHandler.postDelayed(refreshCatalog, 5000);
            }
        });
    }

    private void showOfflineNotice() {
        Toast.makeText(this, "Chưa tải được sản phẩm mới. Đang hiển thị danh sách trên máy.",
                Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        refreshHandler.removeCallbacks(refreshCatalog);
        if (fruitRequest != null) fruitRequest.cancel();
        super.onPause();
    }

    private void showFoods(List<FoodDataManager.FoodItem> items) {
        foods = items;
        categories.clear();
        categories.put(ALL_CATEGORIES, "Tất cả");
        for (FoodDataManager.FoodItem food : foods) {
            String category = food.category.trim();
            if (!category.isEmpty()) {
                categories.putIfAbsent(categoryKey(category), category);
            }
        }
        if (!categories.containsKey(selectedCategory)) selectedCategory = ALL_CATEGORIES;
        renderCategories();
        renderFoodList();
    }

    private static String normalizeSearch(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .replace('đ', 'd')
                .trim()
                .replaceAll("\\s+", " ");
    }

    private static String categoryKey(String category) {
        return category.trim().toLowerCase(Locale.ROOT);
    }

    private void updateCartBadge() {
        int count = FoodDataManager.getCartTotalCount(this);
        btnTopCart.setText(getString(R.string.shop_cart_label, count));
        btnTopCart.setContentDescription(getString(R.string.shop_cart_count, count));
    }

    private int dp(int val) {
        return (int) (val * getResources().getDisplayMetrics().density);
    }

    private void renderCategories() {
        llCategories.removeAllViews();
        for (Map.Entry<String, String> category : categories.entrySet()) {
            String key = category.getKey();
            TextView chip = new TextView(this);
            chip.setText(category.getValue());
            chip.setFocusable(true);
            chip.setMinHeight(dp(48));
            chip.setGravity(Gravity.CENTER);
            chip.setTextSize(14f);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setPadding(dp(18), dp(9), dp(18), dp(9));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(dp(10));
            chip.setLayoutParams(lp);

            boolean isSelected = key.equals(selectedCategory);
            chip.setSelected(isSelected);
            chip.setBackgroundResource(isSelected ? R.drawable.bg_chip_selected : R.drawable.bg_chip_unselected);
            chip.setTextColor(isSelected ? Color.WHITE : Color.parseColor("#1B5E20"));

            chip.setOnClickListener(v -> {
                selectedCategory = key;
                renderCategories();
                renderFoodList();
            });
            llCategories.addView(chip);
        }
    }

    private void renderFoodList() {
        foodAdapter.setNotifyOnChange(false);
        foodAdapter.clear();
        for (FoodDataManager.FoodItem food : foods) {
            boolean matchCat = ALL_CATEGORIES.equals(selectedCategory)
                    || categoryKey(food.category).equals(selectedCategory);
            boolean matchSearch = searchQuery.isEmpty()
                    || normalizeSearch(food.name).contains(searchQuery)
                    || normalizeSearch(food.category).contains(searchQuery);

            if (matchCat && matchSearch) foodAdapter.add(food);
        }
        foodAdapter.notifyDataSetChanged();
        TextView empty = findViewById(R.id.emptyFoodList);
        empty.setText(foods.isEmpty() ? "Quầy chưa có sản phẩm." : "Không tìm thấy sản phẩm phù hợp.");
    }

    private void bindFood(View row, FoodDataManager.FoodItem food) {
        TextView name = row.findViewById(R.id.foodName);
        TextView meta = row.findViewById(R.id.foodMeta);
        TextView price = row.findViewById(R.id.foodPrice);
        ImageView photo = row.findViewById(R.id.foodPhoto);
        TextView emoji = row.findViewById(R.id.foodEmoji);
        name.setText(food.name);
        meta.setText(food.category + "  •  Đánh giá " + food.rating);
        price.setText(FoodDataManager.formatCurrency(food.price));
        FoodThumbnail.bind(food, photo, emoji);
        row.findViewById(R.id.addFood).setOnClickListener(v -> {
            FoodDataManager.addToCart(this, food, 1);
            updateCartBadge();
            Toast.makeText(this, "Đã thêm " + food.name + " vào giỏ!", Toast.LENGTH_SHORT).show();
        });
        row.setOnClickListener(v -> showFoodDetailDialog(food));
    }

    private void showFoodDetailDialog(FoodDataManager.FoodItem food) {
        Button rate = new Button(this);
        rate.setEnabled(false);
        rate.setText("Đang kiểm tra đơn hàng…");
        rate.setAllCaps(false);
        AlertDialog detail = new AlertDialog.Builder(this)
                .setView(rate)
                .setTitle(food.name)
                .setMessage("Phân loại: " + food.category + "  |  Đánh giá: " + food.rating + "/5\n"
                        + "Giá bán: " + FoodDataManager.formatCurrency(food.price) + "\n\n"
                        + food.description)
                .setPositiveButton("Thêm vào giỏ hàng", (dialog, which) -> {
                    FoodDataManager.addToCart(this, food, 1);
                    updateCartBadge();
                    Toast.makeText(this, "Đã thêm " + food.name + " vào giỏ!", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Xem giỏ hàng", (dialog, which) -> {
                    startActivity(new Intent(home_activity.this, cart_activity.class));
                })
                .setNegativeButton("Đóng", null)
                .show();
        String token = AuthSessionManager.getToken(this);
        if (token == null || token.isEmpty()) {
            rate.setText("Đăng nhập để đánh giá");
            return;
        }
        Call<FruitApi.RatingResult> permission = fruitApi.ratingPermission(food.id, "Bearer " + token);
        detail.setOnDismissListener(d -> permission.cancel());
        permission.enqueue(new Callback<FruitApi.RatingResult>() {
            @Override
            public void onResponse(Call<FruitApi.RatingResult> call, Response<FruitApi.RatingResult> response) {
                if (!detail.isShowing()) return;
                FruitApi.RatingResult result = response.body();
                if (!response.isSuccessful() || result == null) {
                    rate.setText(response.code() == 401 ? "Đăng nhập lại để đánh giá" : "Chưa kiểm tra được đơn hàng");
                    return;
                }
                rate.setEnabled(result.canRate);
                if (result.canRate) {
                    rate.setText("Đánh giá sản phẩm (" + result.remaining + " lượt)");
                    rate.setOnClickListener(v -> {
                        detail.dismiss();
                        showRatingDialog(food, result.orderKey);
                    });
                } else {
                    rate.setText(result.alreadyRated ? "Đã dùng hết lượt đánh giá" : "Chỉ đánh giá sau khi đơn hoàn thành");
                }
            }

            @Override
            public void onFailure(Call<FruitApi.RatingResult> call, Throwable error) {
                if (!call.isCanceled()) rate.setText("Chưa kiểm tra được đơn hàng");
            }
        });

    }

    private void showRatingDialog(FoodDataManager.FoodItem food, String orderKey) {
        String token = AuthSessionManager.getToken(this);
        if (token == null || token.isEmpty()) {
            Toast.makeText(this, "Hãy đăng nhập trực tuyến để đánh giá sản phẩm.", Toast.LENGTH_LONG).show();
            return;
        }
        View form = getLayoutInflater().inflate(R.layout.dialog_product_rating, null);
        android.widget.RatingBar stars = form.findViewById(R.id.productStars);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(food.name).setView(form)
                .setNegativeButton("Hủy", null).setPositiveButton("Gửi đánh giá", null).show();
        Button send = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        send.setEnabled(false);
        stars.setOnRatingBarChangeListener((bar, value, fromUser) -> send.setEnabled(value >= 1));
        send.setOnClickListener(v -> {
            send.setEnabled(false);
            stars.setEnabled(false);
            fruitApi.rate(food.id, "Bearer " + token, new FruitApi.RatingRequest((int) stars.getRating(), orderKey))
                    .enqueue(new Callback<FruitApi.RatingResult>() {
                        @Override
                        public void onResponse(Call<FruitApi.RatingResult> call, Response<FruitApi.RatingResult> response) {
                            if (isDestroyed() || isFinishing()) return;
                            FruitApi.RatingResult result = response.body();
                            if (response.isSuccessful() && result != null && result.success) {
                                for (FoodDataManager.FoodItem item : foods) {
                                    if (item.id.equals(food.id)) item.rating = result.rating;
                                }
                                renderFoodList();
                                dialog.dismiss();
                                Toast.makeText(home_activity.this, "Đã lưu đánh giá của bạn", Toast.LENGTH_SHORT).show();
                            } else if (response.code() == 403) {
                                dialog.dismiss();
                                Toast.makeText(home_activity.this, "Đơn này không còn lượt đánh giá cho sản phẩm", Toast.LENGTH_LONG).show();
                            } else {
                                retry(response.code() == 401 ? "Phiên đăng nhập đã hết. Hãy đăng nhập lại."
                                        : "Chưa lưu được đánh giá. Vui lòng thử lại.");
                            }
                        }

                        @Override
                        public void onFailure(Call<FruitApi.RatingResult> call, Throwable error) {
                            if (!isDestroyed() && !isFinishing()) retry("Chưa kết nối được máy chủ. Vui lòng thử lại.");
                        }

                        private void retry(String message) {
                            stars.setEnabled(true);
                            send.setEnabled(true);
                            Toast.makeText(home_activity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
        });
    }
}
