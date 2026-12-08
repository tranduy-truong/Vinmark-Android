package com.project.muse_android.cart;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.gson.*;
import com.project.models.Product;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.network.HomeApiClient;
import com.project.utils.SessionManager;
import java.text.NumberFormat;
import java.util.Locale;
import retrofit2.*;

public final class VinmarkQuantitySheet {
    private final Context context;
    private final Product product;
    private final Runnable onAdded;
    private final BottomSheetDialog dialog;
    private final String token;
    private TextView subtotal, message;
    private VinmarkQuantityStepper stepper;
    private Button add;
    private int quantity = 1;
    private int limit;
    private int stock;
    private boolean ready, busy;

    public static void show(Context context, Product product, Runnable onAdded) {
        new VinmarkQuantitySheet(context, product, onAdded).open();
    }

    private VinmarkQuantitySheet(Context context, Product product, Runnable onAdded) {
        this.context = context;
        this.product = product;
        this.onAdded = onAdded;
        stock = product.getStock();
        dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_Vinmark_Catalog);
        token = new SessionManager(context).getVinmarkToken();
    }

    private void open() {
        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setBackgroundColor(Color.TRANSPARENT);
        content.setPadding(dp(16), dp(18), dp(16), dp(24));
        TextView heading = text("Chọn số lượng", 20);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        content.addView(heading);
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        ImageView photo = new ImageView(context);
        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photo.setPadding(dp(4), dp(4), dp(4), dp(4));
        row.addView(photo, new LinearLayout.LayoutParams(dp(64), dp(64)));
        String image = product.getImages() == null || product.getImages().isEmpty()
                ? null : product.getImages().get(0).getUrl();
        Glide.with(photo).load(image).fitCenter().placeholder(R.drawable.ic_vinmark_image)
                .fallback(R.drawable.ic_vinmark_image).error(R.drawable.ic_vinmark_image).into(photo);
        TextView info = text(product.getName() + "\n" + money(product.getSaleUnitPrice()) + unitSuffix(product), 16);
        info.setPadding(dp(10), 0, 0, 0);
        row.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(row);
        stepper = new VinmarkQuantityStepper(context,
                () -> { if (quantity > 1) quantity--; render(); },
                () -> { if (quantity < limit) quantity++; render(); });
        content.addView(stepper);
        subtotal = text("", 16);
        subtotal.setPadding(0, dp(8), 0, dp(8));
        content.addView(subtotal);
        message = text("", 14);
        message.setTextColor(0xff855024);
        content.addView(message);
        add = VinmarkUi.button(context, "", true, this::confirm);
        content.addView(add, new LinearLayout.LayoutParams(-1, -2));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(content, (view, insets) -> {
            int bottom = insets.getInsetsIgnoringVisibility(
                    androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom;
            view.setPadding(dp(16), dp(18), dp(16), dp(20) + bottom);
            return insets;
        });
        dialog.setContentView(content);
        dialog.show();
        busy = true;
        render();
        refreshLimit(null);
    }

    private void refreshLimit(String notice) {
        if (token == null) {
            applyLimit(VinmarkCartFragment.cart(context).getInt(product.getId(), 0), notice);
            return;
        }
        HomeApiClient.getCatalogApiService().getCart("Bearer " + token).enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (!dialog.isShowing()) return;
                if (response.isSuccessful() && response.body() != null) {
                    JsonElement item = response.body().get(product.getId());
                    applyLimit(item == null ? 0 : item.getAsInt(), notice);
                } else unavailable(response.code() == 401 ? "Phiên đã hết hạn. Hãy đăng nhập lại." : "Không tải được số lượng trong giỏ.");
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable error) {
                if (dialog.isShowing()) unavailable("Không kết nối được với Vinmark.");
            }
        });
    }

    private void unavailable(String error) {
        busy = false;
        ready = false;
        message.setText(error);
        render();
    }

    private void applyLimit(int existing, String notice) {
        busy = false;
        ready = true;
        limit = Math.max(0, Math.min(999, stock) - existing);
        quantity = Math.max(1, Math.min(quantity, limit));
        message.setText(notice != null ? notice : limit == 0 ? "Đã đạt số lượng có thể mua." : "");
        render();
    }

    private void render() {
        subtotal.setText(ready && limit > 0
                ? quantity + unitLabel() + " × " + money(product.getSaleUnitPrice())
                    + " = " + money(quantity * product.getSaleUnitPrice()) : "");
        stepper.render(ready && limit == 0 ? 0 : quantity,
                ready && !busy && limit > 0 && quantity > 1, ready && !busy && quantity < limit);
        add.setEnabled(!busy && (!ready || limit > 0));
        add.setText(busy ? "Đang cập nhật…" : !ready ? "Thử lại" : limit == 0
                ? "Không thể thêm" : "Thêm " + quantity + unitLabel() + " vào giỏ");
    }

    private void confirm() {
        if (busy) return;
        if (!ready) {
            busy = true;
            render();
            refreshLimit(null);
            return;
        }
        if (limit == 0 || quantity > limit) return;
        if (token == null) {
            android.content.SharedPreferences cart = VinmarkCartFragment.cart(context);
            int existing = cart.getInt(product.getId(), 0);
            if (quantity + existing > Math.min(999, product.getStock())) {
                applyLimit(existing, "Số lượng trong giỏ đã thay đổi.");
                return;
            }
            cart.edit().putInt(product.getId(), existing + quantity).remove("request_id").apply();
            success();
            return;
        }
        busy = true;
        dialog.setCancelable(false);
        render();
        JsonArray items = new JsonArray();
        items.add(VinmarkCartFragment.quantityItem(product.getId(), quantity));
        VinmarkCartFragment.updateOnlineCart(token, "add", items, new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (!dialog.isShowing()) return;
                dialog.setCancelable(true);
                if (response.isSuccessful()) {
                    VinmarkCartFragment.cart(context).edit().remove("request_id").apply();
                    success();
                } else if (response.code() == 422) {
                    refreshStock();
                } else refreshLimit("Không thêm được vào giỏ. Hãy thử lại.");
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable error) {
                if (!dialog.isShowing()) return;
                dialog.setCancelable(true);
                refreshLimit("Chưa nhận được kết quả. Hãy kiểm tra số lượng trong giỏ trước khi thử lại.");
            }
        });
    }

    private void refreshStock() {
        HomeApiClient.getCatalogApiService().getProductDetail(product.getId()).enqueue(new Callback<Product>() {
            @Override public void onResponse(Call<Product> call, Response<Product> response) {
                if (!dialog.isShowing()) return;
                if (response.isSuccessful() && response.body() != null) {
                    stock = response.body().getStock();
                } else if (response.code() == 404) {
                    stock = 0;
                } else {
                    unavailable("Không kiểm tra được tồn kho. Hãy thử lại.");
                    return;
                }
                refreshLimit(stock > 0 ? "Tồn kho đã được cập nhật. Hãy kiểm tra lại số lượng." : "Sản phẩm đã hết hàng.");
            }
            @Override public void onFailure(Call<Product> call, Throwable error) {
                if (dialog.isShowing()) unavailable("Không kiểm tra được tồn kho. Hãy thử lại.");
            }
        });
    }

    private void success() {
        dialog.dismiss();
        Toast.makeText(context, "Đã thêm vào giỏ", Toast.LENGTH_SHORT).show();
        if (onAdded != null) onAdded.run();
    }

    private String unitLabel() {
        return product.getUnit() == null || product.getUnit().trim().isEmpty()
                ? "" : " " + product.getUnit().toLowerCase(new Locale("vi"));
    }

    public static String unitSuffix(Product product) {
        return product.getUnit() == null || product.getUnit().trim().isEmpty() ? "" : " / " + product.getUnit().trim();
    }

    public static String money(double value) {
        return NumberFormat.getCurrencyInstance(new Locale("vi", "VN")).format(value);
    }

    public static void readCartCount(Context context, java.util.function.IntConsumer callback) {
        String auth = HomeApiClient.catalogAuthorization(context);
        int localCount = VinmarkCartFragment.cart(context).getAll().values().stream()
                .filter(value -> value instanceof Integer).mapToInt(value -> (Integer) value).sum();
        if (auth == null) {
            callback.accept(localCount);
            return;
        }
        HomeApiClient.getCatalogApiService().getCart(auth).enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                int count = 0;
                for (JsonElement quantity : response.body().asMap().values()) count += quantity.getAsInt();
                callback.accept(count);
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable error) { }
        });
    }

    private TextView text(String value, int size) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(VinmarkUi.INK);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}

