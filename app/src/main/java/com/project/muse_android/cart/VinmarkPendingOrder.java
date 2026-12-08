package com.project.muse_android.cart;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.UUID;

/** Keeps the exact request body until the server returns a definite result. */
final class VinmarkPendingOrder {
    private final SharedPreferences preferences;
    private final String userId;

    VinmarkPendingOrder(Context context, String userId) {
        this.preferences = context.getSharedPreferences("vinmark_pending_orders", Context.MODE_PRIVATE);
        this.userId = userId;
    }

    JsonObject read() {
        if (userId == null) return null;
        String saved = preferences.getString(userId, null);
        if (saved == null) return null;
        try {
            return JsonParser.parseString(saved).getAsJsonObject();
        } catch (RuntimeException error) {
            return null;
        }
    }

    boolean save(JsonObject order, String previousId) {
        if (userId == null) return false;
        order.addProperty("request_id", previousId == null ? UUID.randomUUID().toString() : previousId);
        return preferences.edit().putString(userId, order.toString()).commit();
    }

    void resolve(JsonObject order) {
        if (order.equals(read())) preferences.edit().remove(userId).apply();
    }
}
