package com.example.foodappproject;

import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import com.bumptech.glide.Glide;

final class FoodThumbnail {
    private FoodThumbnail() {}

    static void bind(FoodDataManager.FoodItem food, ImageView photo, TextView emoji) {
        if (food.imageUrl != null && food.imageUrl.startsWith("https://")) {
            photo.setVisibility(View.VISIBLE);
            emoji.setVisibility(View.GONE);
            Glide.with(photo).load(food.imageUrl).centerCrop().error(android.R.drawable.ic_menu_gallery).into(photo);
            return;
        }
        int fallback;
        String photoId;
        switch (food.id) {
            case "fr1": fallback = R.drawable.fruit_fr1; photoId = "5562607"; break;
            case "fr2": fallback = R.drawable.fruit_fr2; photoId = "18408842"; break;
            case "fr3": fallback = R.drawable.fruit_fr3; photoId = "15076701"; break;
            case "fr4": fallback = R.drawable.fruit_fr4; photoId = "30318205"; break;
            case "fr5": fallback = R.drawable.fruit_fr5; photoId = "5945709"; break;
            case "fr6": fallback = R.drawable.fruit_fr6; photoId = "5945789"; break;
            case "fr7": fallback = R.drawable.fruit_fr7; photoId = "38928050"; break;
            case "fr8": fallback = R.drawable.fruit_fr8; photoId = "18237485"; break;
            case "fr9": fallback = R.drawable.fruit_fr9; photoId = "7655897"; break;
            default: fallback = 0; photoId = null;
        }
        photo.setVisibility(photoId == null ? View.GONE : View.VISIBLE);
        emoji.setVisibility(photoId == null ? View.VISIBLE : View.GONE);
        if (photoId == null) {
            Glide.with(photo).clear(photo);
            emoji.setText(food.emoji);
        } else {
            String url = "https://images.pexels.com/photos/" + photoId + "/pexels-photo-" + photoId
                    + ".jpeg?auto=compress&w=400&h=400&fit=crop";
            Glide.with(photo).load(url).centerCrop().placeholder(fallback).error(fallback).into(photo);
        }
    }
}
