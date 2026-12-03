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

    class RatingRequest {
        final int stars;
        final String orderKey;
        RatingRequest(int stars, String orderKey) {
            this.stars = stars;
            this.orderKey = orderKey;
        }
    }

    class RatingResult {
        boolean success;
        String rating;
        boolean canRate;
        boolean alreadyRated;
        int remaining;
        String orderKey;
    }

    @GET("fruits/{id}/rating")
    Call<RatingResult> ratingPermission(@retrofit2.http.Path("id") String id,
                                        @retrofit2.http.Header("Authorization") String authorization);

    @retrofit2.http.PUT("fruits/{id}/rating")
    Call<RatingResult> rate(@retrofit2.http.Path("id") String id,
                            @retrofit2.http.Header("Authorization") String authorization,
                            @retrofit2.http.Body RatingRequest rating);

    @GET("fruits")
    Call<FruitResponse> getFruits();
}
