package com.example.foodappproject;

import java.util.List;
import retrofit2.Call;
import retrofit2.http.GET;

interface FruitApi {
    // Backend trả về { "success": true, "count": 9, "data": [...] }.
    class FruitResponse {
        boolean success;
        List<FoodDataManager.FoodItem> data;
    }

    @GET("fruits")
    Call<FruitResponse> getFruits();
}
