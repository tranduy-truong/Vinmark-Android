package com.project.muse_android.search;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.*;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.project.adapters.ProductAdapter;
import com.project.models.Product;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.cart.VinmarkQuantitySheet;
import com.project.muse_android.explore.CategoryMenuDialog;
import com.project.muse_android.product.ProductDetailActivity;
import com.project.network.HomeApiClient;
import java.text.Normalizer;
import java.util.*;
import retrofit2.*;

public final class VinmarkSearchActivity extends AppCompatActivity {
    static final int GREEN = VinmarkUi.FOREST;
    static final int INK = VinmarkUi.INK;
    private EditText input;
    private LinearLayout recent;
    private TextView status;
    private Button retry;
    private RecyclerView grid;
    private ProductAdapter adapter;
    private SearchHistoryManager history;
    private Call<List<Product>> request;
    private String submitted = "";
    private final Set<String> pendingFavorites = new HashSet<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        history = new SearchHistoryManager(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        LinearLayout root = column();
        root.setBackgroundColor(VinmarkUi.PAPER);
        root.setFocusableInTouchMode(true);
        LinearLayout header = column();
        header.setBackgroundColor(GREEN);
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(dp(4), dp(10), dp(12), dp(12));
        line.addView(icon(R.drawable.ic_vinmark_chevron, "Quay lại", true, this::finish),
                new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout field = new LinearLayout(this);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(getDrawable(R.drawable.bg_vinmark_field));
        LinearLayout.LayoutParams fieldSize = new LinearLayout.LayoutParams(0, dp(48), 1);
        fieldSize.setMargins(0, 0, dp(8), 0);
        line.addView(field, fieldSize);
        ImageView magnifier = new ImageView(this);
        magnifier.setImageResource(R.drawable.ic_vinmark_search);
        magnifier.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        magnifier.setPadding(dp(10), dp(10), dp(7), dp(10));
        field.addView(magnifier, new LinearLayout.LayoutParams(dp(40), -1));
        input = new EditText(this);
        input.setTextColor(INK);
        input.setHintTextColor(VinmarkUi.MUTED);
        input.setHint("Tìm sản phẩm");
        input.setTextSize(15);
        input.setPadding(0, 0, 0, 0);
        input.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(150)});
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.addView(input, new LinearLayout.LayoutParams(0, -1, 1));
        ImageButton clear = icon(R.drawable.ic_vinmark_close_outline, "Xóa từ khóa", false, () -> input.setText(""));
        field.addView(clear, new LinearLayout.LayoutParams(dp(48), -1));
        clear.setVisibility(View.GONE);
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                clear.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
                if (!submitted.equals(s.toString().trim())) resetResults();
            }
            @Override public void afterTextChanged(android.text.Editable text) {}
        });
        input.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH && !(event != null
                    && event.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN)) return false;
            search(input.getText().toString());
            return true;
        });
        Button find = action("Tìm kiếm", true, () -> search(input.getText().toString()));
        find.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x22476900),
                roundedBackground(GREEN, 14), null));
        find.setTextColor(android.graphics.Color.WHITE);
        find.setTextSize(14);
        find.setTypeface(null, android.graphics.Typeface.BOLD);
        find.setPadding(dp(14), 0, dp(14), 0);
        line.addView(find, new LinearLayout.LayoutParams(-2, dp(48)));
        header.addView(line);
        root.addView(header);

        recent = column();
        recent.setPadding(dp(12), dp(10), dp(12), dp(12));
        ScrollView recentScroll = new ScrollView(this);
        recentScroll.addView(recent);
        root.addView(recentScroll, new LinearLayout.LayoutParams(-1, -2));
        status = label("", 15);
        status.setPadding(dp(14), dp(12), dp(14), dp(8));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        root.addView(status);
        retry = action("Thử lại", false, () -> search(submitted));
        root.addView(retry);
        retry.setVisibility(View.GONE);
        grid = new RecyclerView(this);
        grid.setLayoutManager(new GridLayoutManager(this, com.project.muse_android.ui.VinmarkUi.catalogColumns(this)));
        grid.setPadding(dp(5), 0, dp(5), 0);
        grid.setClipToPadding(false);
        adapter = new ProductAdapter(Collections.emptyList(), ProductAdapter.TYPE_VINMARK_GRID, product ->
                startActivity(new Intent(this, ProductDetailActivity.class).putExtra("product_id", product.getId())));
        adapter.setBuyListener(product -> VinmarkQuantitySheet.show(this, product, null));
        adapter.setOnFavoriteClickListener(this::toggleFavorite);
        grid.setAdapter(adapter);
        root.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(0, bars.top, 0, 0);
            view.setPadding(bars.left, 0, bars.right,
                    Math.max(bars.bottom, insets.getInsets(WindowInsetsCompat.Type.ime()).bottom));
            return insets;
        });
        setContentView(root);
        resetResults();
        if (state != null) {
            fillQuery(state.getString("text", ""));
            String query = state.getString("submitted", "");
            if (!query.isEmpty()) search(query);
        }
    }

    void hideKeyboard() {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    private void fillQuery(String value) {
        input.setText(value);
        input.setSelection(input.length());
    }

    private void resetResults() {
        if (grid == null) return;
        if (request != null) request.cancel();
        request = null;
        submitted = "";
        grid.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        status.setVisibility(View.GONE);
        recent.setVisibility(View.VISIBLE);
        recent.removeAllViews();
        List<String> queries = history.getHistory();
        if (!queries.isEmpty()) {
            TextView title = label("Tìm kiếm gần đây", 17);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            recent.addView(title);
            for (String query : queries) {
                LinearLayout row = new LinearLayout(this);
                Button entry = action(query, false, () -> { fillQuery(query); search(query); });
                entry.setGravity(Gravity.CENTER_VERTICAL);
                row.addView(entry, new LinearLayout.LayoutParams(0, dp(48), 1));
                row.addView(icon(R.drawable.ic_vinmark_close_outline, "Xóa " + query, false, () -> {
                    history.removeHistory(query);
                    resetResults();
                }), new LinearLayout.LayoutParams(dp(48), dp(48)));
                recent.addView(row);
            }
        }
        recent.addView(action("Tìm theo danh mục", false, () -> {
            hideKeyboard();
            new CategoryMenuDialog().show(getSupportFragmentManager(), "categories");
        }));
    }

    private void search(String value) {
        String query = value.trim();
        if (query.isEmpty()) { input.setError("Nhập tên sản phẩm"); return; }
        if (request != null) request.cancel();
        hideKeyboard();
        submitted = query;
        history.addHistory(query);
        recent.setVisibility(View.GONE);
        grid.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        status.setVisibility(View.VISIBLE);
        status.setText("Đang tìm sản phẩm…");
        loadProducts(query, query, false);
    }

    private void loadProducts(String query, String serverQuery, boolean localMatch) {
        request = HomeApiClient.getCatalogApiService().searchProducts(serverQuery, HomeApiClient.catalogAuthorization(this));
        request.enqueue(new Callback<List<Product>>() {
            @Override public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (call != request || isFinishing()) return;
                if (!response.isSuccessful() || response.body() == null) { showFailure(); return; }
                List<Product> items = response.body();
                if (items.isEmpty() && !localMatch) {
                    loadProducts(query, "", true);
                    return;
                }
                if (localMatch) {
                    List<Product> matches = new ArrayList<>();
                    for (Product product : items) if (fold(product.getName()).contains(fold(query))) matches.add(product);
                    items = matches;
                }
                adapter.setData(items);
                grid.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
                grid.scrollToPosition(0);
                status.setText(items.isEmpty() ? "Không tìm thấy sản phẩm phù hợp" : items.size() + " sản phẩm");
            }
            @Override public void onFailure(Call<List<Product>> call, Throwable error) {
                if (call == request && !call.isCanceled() && !isFinishing()) showFailure();
            }
        });
    }

    private void toggleFavorite(Product product) {
        if (HomeApiClient.catalogAuthorization(this) == null) {
            Toast.makeText(this, "Vui lòng đăng nhập để lưu yêu thích", Toast.LENGTH_SHORT).show();
            return;
        }
        String id = product.getId();
        if (!pendingFavorites.add(id)) return;
        boolean favorite = !product.isFavorite();
        com.project.utils.WishlistManager manager = com.project.utils.WishlistManager.getInstance(this);
        com.project.utils.WishlistManager.WishlistCallback<com.project.models.WishlistResponse> callback =
                new com.project.utils.WishlistManager.WishlistCallback<com.project.models.WishlistResponse>() {
                    @Override public void onSuccess(com.project.models.WishlistResponse result) {
                        pendingFavorites.remove(id);
                        if (isDestroyed()) return;
                        product.setFavorite(favorite);
                        adapter.notifyDataSetChanged();
                    }
                    @Override public void onError(String message) {
                        pendingFavorites.remove(id);
                        if (!isDestroyed()) Toast.makeText(VinmarkSearchActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                };
        if (favorite) manager.addToWishlist(id, callback);
        else manager.removeFromWishlist(id, callback);
    }

    private void showFailure() {
        status.setText("Không tải được kết quả tìm kiếm.");
        retry.setVisibility(View.VISIBLE);
    }

    static String fold(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd');
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    TextView label(String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(INK);
        return view;
    }

    Button action(String text, boolean onGreen, Runnable callback) {
        Button button = new Button(this, null, android.R.attr.borderlessButtonStyle);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(onGreen ? 0xffffffff : GREEN);
        button.setOnClickListener(view -> callback.run());
        return button;
    }

    ImageButton icon(int resource, String label, boolean onGreen, Runnable callback) {
        ImageButton button = new ImageButton(this);
        button.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        button.setImageResource(resource);
        button.setColorFilter(onGreen ? 0xffffffff : GREEN);
        if (resource == R.drawable.ic_vinmark_chevron) button.setRotation(90);
        button.setContentDescription(label);
        button.setOnClickListener(view -> callback.run());
        return button;
    }

    private android.graphics.drawable.GradientDrawable roundedBackground(int color, int radius) {
        android.graphics.drawable.GradientDrawable background = new android.graphics.drawable.GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        return background;
    }

    int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("text", input.getText().toString());
        state.putString("submitted", submitted);
        super.onSaveInstanceState(state);
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
