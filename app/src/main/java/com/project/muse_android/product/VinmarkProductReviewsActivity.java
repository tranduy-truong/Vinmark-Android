package com.project.muse_android.product;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.project.adapters.ProductReviewAdapter;
import com.project.models.ProductReview;
import com.project.models.ReviewResponse;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.network.HomeApiClient;
import java.util.*;
import retrofit2.*;

public final class VinmarkProductReviewsActivity extends AppCompatActivity {
    private static final int GREEN = VinmarkUi.FOREST, INK = VinmarkUi.INK;
    private final List<ProductReview> reviews = new ArrayList<>();
    private ProductReviewAdapter adapter;
    private TextView summary, stars, status;
    private Chip all, photos, ratings;
    private Button retry;
    private String productId;
    private int rating;
    private boolean withPhotos, loaded;
    private String keyword = "";
    private Call<ReviewResponse> request;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        productId = getIntent().getStringExtra("product_id");
        if (!HomeApiClient.isVinmarkProduct(productId)) { finish(); return; }
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        LinearLayout root = column();
        root.setBackgroundColor(VinmarkUi.PAPER);
        root.setFocusableInTouchMode(true);
        LinearLayout header = VinmarkUi.toolbar(this, "Đánh giá sản phẩm", this::finish);
        VinmarkUi.greenToolbar(header);
        root.addView(header);
        LinearLayout overview = column();
        overview.setBackgroundColor(0xffffffff);
        overview.setPadding(dp(16), dp(12), dp(16), dp(6));
        TextView product = label(getIntent().getStringExtra("product_name"), 17, INK);
        product.setTypeface(null, android.graphics.Typeface.BOLD);
        overview.addView(product);
        summary = label("", 23, GREEN);
        summary.setTypeface(null, android.graphics.Typeface.BOLD);
        overview.addView(summary);
        stars = label("", 20, 0xff9a6700);
        overview.addView(stars);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(15);
        search.setHint("Tìm trong đánh giá");
        search.setTextColor(INK);
        search.setHintTextColor(VinmarkUi.MUTED);
        search.setBackgroundResource(R.drawable.bg_vinmark_field);
        search.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams searchSize = new LinearLayout.LayoutParams(-1, dp(48));
        searchSize.topMargin = dp(8);
        overview.addView(search, searchSize);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                keyword = s.toString().trim();
                filter();
            }
            @Override public void afterTextChanged(android.text.Editable text) {}
        });
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        all = chip(chips, "Tất cả", () -> { rating = 0; withPhotos = false; search.setText(""); filter(); });
        photos = chip(chips, "Có hình ảnh", () -> { withPhotos = !withPhotos; filter(); });
        ratings = chip(chips, "Số sao", this::chooseRating);
        chipScroll.addView(chips);
        overview.addView(chipScroll);
        root.addView(overview);
        status = label("Đang tải đánh giá…", 15, INK);
        status.setPadding(dp(16), dp(12), dp(16), dp(12));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);
        retry = new Button(this);
        retry.setText("Thử lại");
        retry.setTextColor(GREEN);
        retry.setOnClickListener(view -> load());
        retry.setVisibility(View.GONE);
        root.addView(retry);
        RecyclerView list = new RecyclerView(this);
        list.setBackgroundColor(0xffffffff);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductReviewAdapter(new ArrayList<>());
        adapter.setOnImageClickListener((images, index, review) -> startActivity(
                new Intent(this, FullScreenReviewImageActivity.class)
                        .putStringArrayListExtra("images", new ArrayList<>(images))
                        .putExtra("position", index).putExtra("product_id", productId)
                        .putExtra("user_name", review.getCustomerName()).putExtra("user_avatar", review.getUserAvatar())));
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(0, bars.top, 0, 0);
            view.setPadding(bars.left, 0, bars.right, Math.max(bars.bottom,
                    insets.getInsets(WindowInsetsCompat.Type.ime()).bottom));
            return insets;
        });
        setContentView(root);
        load();
    }

    private void load() {
        if (request != null) request.cancel();
        status.setVisibility(View.VISIBLE);
        status.setText("Đang tải đánh giá…");
        retry.setVisibility(View.GONE);
        request = HomeApiClient.getCatalogApiService().getProductReviews(productId);
        request.enqueue(new Callback<ReviewResponse>() {
            @Override public void onResponse(Call<ReviewResponse> call, Response<ReviewResponse> response) {
                if (call != request || isFinishing()) return;
                if (!response.isSuccessful() || response.body() == null || response.body().getData() == null) {
                    loadError();
                    return;
                }
                reviews.clear();
                reviews.addAll(response.body().getData());
                int total = response.body().getTotal();
                double average = reviews.stream().mapToInt(ProductReview::getRating).average().orElse(0);
                summary.setText(total == 0 ? "0 đánh giá" : String.format(Locale.forLanguageTag("vi-VN"),
                        "%.1f/5 · %d đánh giá", average, total));
                int rounded = (int) Math.round(average);
                StringBuilder score = new StringBuilder();
                for (int index = 0; index < 5; index++) score.append(index < rounded ? '★' : '☆');
                stars.setText(total == 0 ? "" : score);
                loaded = true;
                filter();
            }
            @Override public void onFailure(Call<ReviewResponse> call, Throwable error) {
                if (call == request && !call.isCanceled() && !isFinishing()) loadError();
            }
        });
    }

    private void chooseRating() {
        String[] labels = {"Mọi số sao", "1 sao", "2 sao", "3 sao", "4 sao", "5 sao"};
        new MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_Vinmark_Review)
                .setTitle("Lọc theo số sao").setSingleChoiceItems(labels, rating, (dialog, option) -> {
                    rating = option;
                    filter();
                    dialog.dismiss();
                }).setNegativeButton("Hủy", null).show();
    }

    private void filter() {
        tint(all, !withPhotos && rating == 0);
        tint(photos, withPhotos);
        tint(ratings, rating > 0);
        ratings.setText(rating > 0 ? rating + " sao" : "Số sao");
        if (!loaded) return;
        String query = keyword.toLowerCase(Locale.ROOT);
        List<ProductReview> matches = new ArrayList<>();
        for (ProductReview review : reviews) {
            if (withPhotos && review.getImages().isEmpty()) continue;
            if (rating != 0 && review.getRating() != rating) continue;
            if (!query.isEmpty() && !contains(review.getContent(), query) && !contains(review.getCustomerName(), query)) continue;
            matches.add(review);
        }
        adapter.updateData(matches);
        status.setVisibility(matches.isEmpty() ? View.VISIBLE : View.GONE);
        status.setText(reviews.isEmpty() ? "Sản phẩm chưa có đánh giá" : "Không có đánh giá phù hợp");
    }

    private boolean contains(String text, String query) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(query);
    }

    private void loadError() {
        status.setText("Không tải được đánh giá.");
        retry.setVisibility(View.VISIBLE);
    }

    private Chip chip(LinearLayout row, String text, Runnable callback) {
        Chip chip = new Chip(this);
        chip.setText(text);
        chip.setMinHeight(dp(44));
        chip.setOnClickListener(view -> callback.run());
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-2, -2);
        size.rightMargin = dp(6);
        row.addView(chip, size);
        return chip;
    }

    private void tint(Chip chip, boolean active) {
        chip.setChipBackgroundColor(ColorStateList.valueOf(active ? GREEN : VinmarkUi.LEAF));
        chip.setTextColor(active ? 0xffffffff : INK);
        chip.setSelected(active);
    }

    private LinearLayout column() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    private TextView label(String value, int size, int color) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        return label;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
