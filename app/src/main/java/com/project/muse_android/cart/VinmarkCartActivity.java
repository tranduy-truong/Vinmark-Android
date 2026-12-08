package com.project.muse_android.cart;

import android.content.Context;
import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import com.project.models.Product;

public class VinmarkCartActivity extends AppCompatActivity {
    public static void addProduct(Context context, Product product) {
        VinmarkCartFragment.addProduct(context, product);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(android.R.id.content, new VinmarkCartFragment())
                    .commit();
        }
    }
}
