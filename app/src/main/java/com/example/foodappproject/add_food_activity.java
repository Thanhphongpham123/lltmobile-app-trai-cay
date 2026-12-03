package com.example.foodappproject;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class add_food_activity extends AppCompatActivity {

    public static class ProductPhoto extends androidx.lifecycle.ViewModel {
        final androidx.lifecycle.MutableLiveData<Boolean> uploading = new androidx.lifecycle.MutableLiveData<>(false);
        final String productId = "custom_" + java.util.UUID.randomUUID();
        enum Publish { READY, SENDING, FAILED, SAVED }
        final androidx.lifecycle.MutableLiveData<Publish> publish = new androidx.lifecycle.MutableLiveData<>(Publish.READY);
        String url;
        android.net.Uri preview;
        boolean failed;

        void select(android.content.Context app, android.net.Uri uri) {
            preview = uri;
            url = null;
            failed = false;
            uploading.setValue(true);
            new Thread(() -> {
                try {
                    url = AvatarUpload.upload(app, uri);
                } catch (Exception e) {
                    failed = true;
                }
                uploading.postValue(false);
            }, "product-photo").start();
        }
    }

    private ProductPhoto photo;
    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("productPhotoUrl", photo.url);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_food);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        ImageButton btnBack = findViewById(R.id.btnBackAddFood);
        btnBack.setOnClickListener(v -> finish());

        EditText edtName = findViewById(R.id.edtFoodName);
        EditText edtCat = findViewById(R.id.edtFoodCategory);
        Spinner categoryPicker = findViewById(R.id.categorySpinner);
        List<String> categories = new ArrayList<>(Arrays.asList(
                "Hộp cắt sẵn", "Mix thập cẩm", "Trái cây dầm", "Nước ép tươi"));
        for (FoodDataManager.FoodItem item : FoodDataManager.getAllFoods(this)) {
            if (item.category == null) continue;
            String category = item.category.trim();
            if (!category.isEmpty() && !categories.contains(category)) categories.add(category);
        }
        List<String> choices = new ArrayList<>(categories);
        choices.add("＋ Thêm loại mới");
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this, R.layout.item_product_category, choices) {
            @Override
            public View getView(int position, View recycled, android.view.ViewGroup parent) {
                android.widget.TextView row = (android.widget.TextView) super.getView(position, recycled, parent);
                row.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_category_expand, 0);
                return row;
            }
        };
        adapter.setDropDownViewResource(R.layout.item_product_category);
        categoryPicker.setAdapter(adapter);
        categoryPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parent, View row, int position, long id) {
                edtCat.setVisibility(position == categories.size() ? View.VISIBLE : View.GONE);
            }
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        EditText edtPrice = findViewById(R.id.edtFoodPrice);
        EditText edtDesc = findViewById(R.id.edtFoodDesc);
        Button btnSave = findViewById(R.id.btnSaveNewFood);

        View choose = findViewById(R.id.selectProductPhoto);
        android.widget.TextView photoAction = findViewById(R.id.productPhotoAction);
        android.widget.ImageView preview = findViewById(R.id.productPreview);
        photo = new androidx.lifecycle.ViewModelProvider(this).get(ProductPhoto.class);
        if (photo.preview == null && savedInstanceState != null) {
            photo.url = savedInstanceState.getString("productPhotoUrl");
        }
        androidx.activity.result.ActivityResultLauncher<String> picker = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                    if (uri != null) photo.select(getApplicationContext(), uri);
                });
        choose.setOnClickListener(v -> picker.launch("image/*"));
        photo.uploading.observe(this, busy -> {
            choose.setEnabled(!busy);
            btnSave.setEnabled(!busy && !photo.failed);
            Object image = photo.preview != null ? photo.preview : photo.url;
            if (image != null) {
                preview.setVisibility(android.view.View.VISIBLE);
                com.bumptech.glide.Glide.with(this).load(image).fitCenter().into(preview);
            }
            if (busy) photoAction.setText("Đang tải ảnh…");
            else if (photo.failed) photoAction.setText("Tải ảnh thất bại · Chọn lại ảnh");
            else if (image != null) photoAction.setText("Đổi ảnh");
            choose.setContentDescription("Ảnh sản phẩm, " + photoAction.getText());
        });

        photo.publish.observe(this, status -> {
            boolean sending = status == ProductPhoto.Publish.SENDING;
            btnSave.setEnabled(!sending && !Boolean.TRUE.equals(photo.uploading.getValue()) && !photo.failed);
            choose.setEnabled(!sending && !Boolean.TRUE.equals(photo.uploading.getValue()));
            edtName.setEnabled(!sending);
            categoryPicker.setEnabled(!sending);
            edtCat.setEnabled(!sending);
            edtPrice.setEnabled(!sending);
            edtDesc.setEnabled(!sending);
            btnSave.setText(sending ? "Đang lưu…" : "Lưu vào quầy trái cây");
            if (status == ProductPhoto.Publish.SAVED) {
                Toast.makeText(this, "Đã thêm sản phẩm vào quầy trái cây", Toast.LENGTH_SHORT).show();
                finish();
            } else if (status == ProductPhoto.Publish.FAILED) {
                Toast.makeText(this, "Chưa đồng bộ được với máy chủ. Hãy kiểm tra kết nối rồi bấm Lưu lại.", Toast.LENGTH_LONG).show();
            }
        });
        btnSave.setOnClickListener(v -> {
            String name = edtName.getText().toString().trim();
            boolean newCategory = categoryPicker.getSelectedItemPosition() == categories.size();
            String cat = newCategory ? edtCat.getText().toString().trim() : categoryPicker.getSelectedItem().toString();
            if (newCategory && cat.isEmpty()) {
                edtCat.setError("Nhập tên loại sản phẩm");
                edtCat.requestFocus();
                return;
            }
            for (String existing : categories) {
                if (existing.equalsIgnoreCase(cat)) {
                    cat = existing;
                    break;
                }
            }
            String priceStr = edtPrice.getText().toString().trim();
            String desc = edtDesc.getText().toString().trim();

            if (name.isEmpty()) {
                edtName.setError("Vui lòng nhập tên hộp trái cây");
                return;
            }
            int price = 45000;
            try {
                price = Integer.parseInt(priceStr);
            } catch (Exception ignored) {
            }

            FoodDataManager.FoodItem item = new FoodDataManager.FoodItem(photo.productId, name, cat, price, "5.0",
                    desc.isEmpty() ? "Trái cây tươi gọt sẵn trong ngày, tặng kèm muối ớt Tây Ninh." : desc, "🍇");
            item.imageUrl = photo.url;
            photo.publish.setValue(ProductPhoto.Publish.SENDING);
            android.content.Context app = getApplicationContext();
            ApiClient.executeBackground(() -> {
                boolean saved = FoodDataManager.publishFood(app, item);
                photo.publish.postValue(saved ? ProductPhoto.Publish.SAVED : ProductPhoto.Publish.FAILED);
            });
        });
    }
}
