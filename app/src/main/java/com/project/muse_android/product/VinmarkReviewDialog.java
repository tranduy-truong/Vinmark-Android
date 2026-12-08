package com.project.muse_android.product;

import android.content.Intent;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;
import android.view.Gravity;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.project.models.Order;
import com.project.muse_android.auth.AuthActivity;
import com.project.network.HomeApiClient;
import com.project.utils.SessionManager;

import java.util.List;
import java.util.LinkedHashMap;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class VinmarkReviewDialog {
    private VinmarkReviewDialog() {}

    public static boolean canReview(Order order) {
        return order.getItems() != null && order.getItems().stream().anyMatch(Order.OrderItem::isReviewable);
    }

    public static void show(AppCompatActivity activity, Order order, Runnable onSaved) {
        if (!canReview(order)) return;
        LinkedHashMap<String, Order.OrderItem> unique = new LinkedHashMap<>();
        for (Order.OrderItem item : order.getItems()) {
            if (item.isReviewable()) unique.putIfAbsent(item.getProductId(), item);
        }
        List<Order.OrderItem> items = new java.util.ArrayList<>(unique.values());
        if (items.size() == 1) {
            showForm(activity, order, items.get(0), onSaved);
        } else {
            String[] names = items.stream().map(Order.OrderItem::getName).toArray(String[]::new);
            new MaterialAlertDialogBuilder(activity).setTitle("Chọn sản phẩm để đánh giá")
                    .setItems(names, (dialog, index) -> showForm(activity, order, items.get(index), onSaved))
                    .setNegativeButton("Hủy", null).show();
        }
    }

    private static void showForm(AppCompatActivity activity, Order order, Order.OrderItem item, Runnable onSaved) {
        SessionManager session = new SessionManager(activity);
        if (session.getVinmarkToken() == null) {
            openLogin(activity);
            return;
        }

        com.google.android.material.bottomsheet.BottomSheetDialog dialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(activity);
        android.widget.ScrollView scroll = new android.widget.ScrollView(activity);
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setBackgroundColor(0xffffffff);
        form.setPadding(dp(activity, 16), dp(activity, 8), dp(activity, 16), dp(activity, 16));
        scroll.addView(form);
        LinearLayout header = new LinearLayout(activity);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(activity, "Đánh giá sản phẩm", 20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        android.widget.ImageButton close = new android.widget.ImageButton(activity);
        close.setImageResource(R.drawable.ic_vinmark_close_outline);
        close.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        close.setContentDescription("Đóng");
        close.setOnClickListener(view -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(dp(activity, 48), dp(activity, 48)));
        form.addView(header);
        LinearLayout product = new LinearLayout(activity);
        product.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView photo = new android.widget.ImageView(activity);
        photo.setBackgroundColor(VinmarkUi.PAPER);
        product.addView(photo, new LinearLayout.LayoutParams(dp(activity, 54), dp(activity, 54)));
        com.bumptech.glide.Glide.with(photo).load(item.getImage()).fitCenter()
                .placeholder(R.drawable.ic_vinmark_image).fallback(R.drawable.ic_vinmark_image)
                .error(R.drawable.ic_vinmark_image).into(photo);
        String orderLabel = order.getId() == null ? "" : "\nĐơn #" + order.getId();
        TextView productLabel = text(activity, item.getName() + orderLabel, 16);
        productLabel.setPadding(dp(activity, 12), 0, 0, 0);
        product.addView(productLabel, new LinearLayout.LayoutParams(0, -2, 1));
        form.addView(product);

        int[] selected = {0};
        String[] labels = {"Rất không hài lòng", "Không hài lòng", "Bình thường", "Hài lòng", "Rất hài lòng"};
        LinearLayout stars = new LinearLayout(activity);
        TextView ratingLabel = text(activity, "Chọn số sao", 15);
        for (int score = 1; score <= 5; score++) {
            int value = score;
            TextView star = text(activity, "☆", 26);
            star.setTextColor(0xff687568);
            star.setGravity(Gravity.CENTER);
            star.setContentDescription(value + " sao");
            star.setFocusable(true);
            star.setOnClickListener(view -> {
                selected[0] = value;
                for (int index = 0; index < stars.getChildCount(); index++) {
                    TextView option = (TextView) stars.getChildAt(index);
                    option.setText(index < value ? "★" : "☆");
                    option.setTextColor(index < value ? 0xff9a6700 : 0xff687568);
                    option.setSelected(index + 1 == value);
                }
                ratingLabel.setText(value + "/5 · " + labels[value - 1]);
            });
            stars.addView(star, new LinearLayout.LayoutParams(0, dp(activity, 48), 1));
        }
        form.addView(stars);
        ratingLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ratingLabel.setPadding(0, 0, 0, dp(activity, 12));
        form.addView(ratingLabel);

        com.google.android.material.textfield.TextInputLayout box =
                new com.google.android.material.textfield.TextInputLayout(activity);
        box.setHint("Nhận xét về sản phẩm (tùy chọn)");
        box.setDefaultHintTextColor(android.content.res.ColorStateList.valueOf(VinmarkUi.MUTED));
        box.setBoxBackgroundMode(com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setBoxStrokeColor(VinmarkUi.FOREST);
        box.setCounterEnabled(true);
        box.setCounterMaxLength(1000);
        EditText comment = new com.google.android.material.textfield.TextInputEditText(box.getContext());
        comment.setTextColor(VinmarkUi.INK);
        comment.setMinLines(3);
        comment.setGravity(Gravity.TOP);
        comment.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        comment.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        box.addView(comment, new LinearLayout.LayoutParams(-1, -2));
        form.addView(box);
        TextView errorLabel = text(activity, "", 14);
        errorLabel.setTextColor(VinmarkUi.ERROR);
        errorLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(errorLabel);
        com.google.android.material.button.MaterialButton submit =
                new com.google.android.material.button.MaterialButton(activity);
        submit.setAllCaps(false);
        submit.setText("Gửi đánh giá");
        submit.setTextColor(0xffffffff);
        submit.setBackgroundTintList(android.content.res.ColorStateList.valueOf(VinmarkUi.FOREST));
        form.addView(submit, new LinearLayout.LayoutParams(-1, dp(activity, 52)));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll, (view, insets) -> {
            int bottom = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.navigationBars()).bottom;
            form.setPadding(dp(activity, 16), dp(activity, 8), dp(activity, 16), dp(activity, 16) + bottom);
            return insets;
        });
        dialog.setContentView(scroll);
        if (dialog.getWindow() != null) dialog.getWindow().setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        submit.setOnClickListener(button -> {
            String token = session.getVinmarkToken();
            if (token == null) {
                openLogin(activity);
                return;
            }
            int rating = selected[0];
            if (rating == 0) {
                errorLabel.setText("Hãy chọn số sao");
                return;
            }
            JsonObject body = new JsonObject();
            body.addProperty("product_id", item.getProductId());
            body.addProperty("rating", rating);
            body.addProperty("comment", comment.getText().toString().trim());
            errorLabel.setText("");
            submit.setText("Đang gửi…");
            button.setEnabled(false);
            close.setEnabled(false);
            dialog.setCancelable(false);
            dialog.getBehavior().setDraggable(false);
            HomeApiClient.getCatalogApiService().submitReview("Bearer " + token, body).enqueue(new Callback<JsonObject>() {
                @Override
                public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                    if (activity.isDestroyed() || activity.isFinishing()) return;
                    button.setEnabled(true);
                    submit.setText("Gửi đánh giá");
                    close.setEnabled(true);
                    dialog.setCancelable(true);
                    dialog.getBehavior().setDraggable(true);
                    if (response.isSuccessful()) {
                        dialog.dismiss();
                        Toast.makeText(activity, "Đã gửi đánh giá", Toast.LENGTH_SHORT).show();
                        onSaved.run();
                    } else if (response.code() == 401) {
                        session.clearSession();
                        errorLabel.setText("Phiên đã hết hạn. Bấm Gửi đánh giá để đăng nhập lại.");
                    } else {
                        String message = "Không gửi được đánh giá";
                        if (response.errorBody() != null) {
                            try (okhttp3.ResponseBody error = response.errorBody()) {
                                message = JsonParser.parseString(error.string()).getAsJsonObject().get("message").getAsString();
                            } catch (Exception ignored) {
                                // Use fallback when there is no JSON message.
                            }
                        }
                        errorLabel.setText(message);
                    }
                }

                @Override
                public void onFailure(Call<JsonObject> call, Throwable error) {
                    if (!activity.isDestroyed()) {
                        button.setEnabled(true);
                    submit.setText("Gửi đánh giá");
                    close.setEnabled(true);
                    dialog.setCancelable(true);
                    dialog.getBehavior().setDraggable(true);
                        errorLabel.setText("Không kết nối được với Vinmark. Hãy thử lại.");
                    }
                }
            });
        });
        dialog.show();
    }

    private static TextView text(AppCompatActivity activity, String value, int size) {
        TextView label = new TextView(activity);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(VinmarkUi.INK);
        return label;
    }

    private static int dp(AppCompatActivity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private static void openLogin(AppCompatActivity activity) {
        activity.startActivity(new Intent(activity, AuthActivity.class).putExtra("from_checkout", true));
    }
}
