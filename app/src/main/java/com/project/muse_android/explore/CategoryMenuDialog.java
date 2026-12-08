package com.project.muse_android.explore;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import androidx.activity.ComponentDialog;
import androidx.activity.OnBackPressedCallback;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.DialogFragment;
import com.bumptech.glide.Glide;
import com.project.models.Category;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.main.MainActivity;
import com.project.muse_android.product.CategoryProductsActivity;
import com.project.network.HomeApiClient;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.*;

public class CategoryMenuDialog extends DialogFragment {
    private static final int GREEN = VinmarkUi.FOREST;
    private static final int INK = VinmarkUi.INK;
    private static final int TINT = VinmarkUi.LEAF;
    private static final Category ALL = new Category("all", "Tất cả");
    private final List<Category> categories = new ArrayList<>();
    private LinearLayout panel, groups, results;
    private ScrollView resultScroll;
    private EditText search;
    private View clear;
    private String selected = "all";
    private boolean loaded, failed, closing;
    private Call<List<Category>> request;

    @Override public Dialog onCreateDialog(Bundle state) {
        ComponentDialog dialog = new ComponentDialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.getOnBackPressedDispatcher().addCallback(new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (panel == null) return;
                WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(panel);
                if (insets != null && insets.isVisible(WindowInsetsCompat.Type.ime())) {
                    hideKeyboard();
                } else close(null);
            }
        });
        dialog.setCanceledOnTouchOutside(false);
        return dialog;
    }

    @Override public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        if (state != null) selected = state.getString("group", "all");
        FrameLayout overlay = new FrameLayout(requireContext());
        overlay.setClickable(true);
        panel = column();
        panel.setBackgroundColor(Color.WHITE);
        panel.setFocusableInTouchMode(true);
        panel.setTranslationX(-getResources().getDisplayMetrics().widthPixels);
        overlay.addView(panel, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout header = new LinearLayout(requireContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(GREEN);
        panel.addView(header);
        header.addView(headerButton("Đóng", R.drawable.ic_vinmark_close_outline, () -> close(null)), headerParams());
        MainActivity activity = (MainActivity) requireActivity();
        header.addView(headerButton("Trang chủ", R.drawable.ic_vinmark_home_outline,
                () -> close(activity::showVinmarkHome)), headerParams());

        LinearLayout field = new LinearLayout(requireContext());
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setBackground(surface(Color.WHITE, 10));
        header.addView(field, new LinearLayout.LayoutParams(0, dp(52), 1));
        ImageView magnifier = new ImageView(requireContext());
        magnifier.setImageResource(R.drawable.ic_vinmark_search);
        magnifier.setScaleType(ImageView.ScaleType.CENTER);
        field.addView(magnifier, new LinearLayout.LayoutParams(dp(36), -1));
        search = new EditText(requireContext());
        search.setSingleLine();
        search.setTextSize(14);
        search.setTextColor(INK);
        search.setHintTextColor(VinmarkUi.MUTED);
        search.setHint("Tìm danh mục");
        search.setBackgroundColor(Color.TRANSPARENT);
        search.setPadding(0, 0, dp(4), 0);
        search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, action, event) -> {
            if (action != android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            return true;
        });
        field.addView(search, new LinearLayout.LayoutParams(0, -1, 1));
        ImageButton clearButton = new ImageButton(requireContext());
        clearButton.setBackgroundColor(Color.TRANSPARENT);
        clearButton.setImageResource(R.drawable.ic_vinmark_close_outline);
        clearButton.setColorFilter(GREEN);
        clearButton.setContentDescription("Xóa tìm kiếm");
        clearButton.setOnClickListener(v -> search.setText(""));
        field.addView(clearButton, new LinearLayout.LayoutParams(dp(44), -1));
        clear = clearButton;

        LinearLayout body = new LinearLayout(requireContext());
        panel.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
        ScrollView groupScroll = new ScrollView(requireContext());
        groupScroll.setBackgroundColor(0xfff2f5ef);
        groups = column();
        groupScroll.addView(groups);
        body.addView(groupScroll, new LinearLayout.LayoutParams(0, -1, 29));
        resultScroll = new ScrollView(requireContext());
        results = column();
        results.setPadding(dp(10), dp(12), dp(10), dp(12));
        resultScroll.addView(results);
        body.addView(resultScroll, new LinearLayout.LayoutParams(0, -1, 71));
        ViewCompat.setOnApplyWindowInsetsListener(panel, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(bars.left + dp(8), bars.top + dp(8), bars.right + dp(8), dp(8));
            body.setPadding(bars.left, 0, bars.right,
                    insets.getInsets(WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.ime()).bottom);
            return insets;
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderResults(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        if (state != null) search.setText(state.getString("query", ""));
        panel.requestFocus();
        renderGroups();
        load();
        return overlay;
    }

    @Override public void onStart() {
        super.onStart();
        Window window = requireDialog().getWindow();
        if (window == null) return;
        window.setBackgroundDrawableResource(android.R.color.transparent);
        window.setLayout(-1, -1);
        window.setWindowAnimations(0);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        WindowCompat.setDecorFitsSystemWindows(window, false);
        window.setStatusBarColor(GREEN);
        window.setNavigationBarColor(Color.TRANSPARENT);
        WindowCompat.getInsetsController(window, window.getDecorView()).setAppearanceLightStatusBars(false);
        panel.post(() -> {
            if (!closing && getView() != null) panel.animate().translationX(0)
                    .setDuration(duration(270)).setInterpolator(new DecelerateInterpolator()).start();
        });
    }

    private long duration(long millis) {
        return android.os.Build.VERSION.SDK_INT < 26 || android.animation.ValueAnimator.areAnimatorsEnabled() ? millis : 0;
    }

    private void close(Runnable after) {
        if (closing || panel == null) return;
        closing = true;
        hideKeyboard();
        panel.animate().cancel();
        panel.animate().translationX(-panel.getWidth()).setDuration(duration(210))
                .setInterpolator(new AccelerateInterpolator()).withEndAction(() -> {
                    if (!isAdded()) return;
                    dismissAllowingStateLoss();
                    if (after != null) after.run();
                }).start();
    }

    private void hideKeyboard() {
        ((InputMethodManager) requireContext().getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    private void load() {
        loaded = false;
        failed = false;
        renderResults();
        request = HomeApiClient.getCatalogApiService().getCategories();
        request.enqueue(new Callback<List<Category>>() {
            @Override public void onResponse(Call<List<Category>> call, Response<List<Category>> response) {
                if (call != request || getView() == null) return;
                if (response.isSuccessful() && response.body() != null) {
                    categories.clear();
                    for (Category category : response.body()) {
                        if (category != null && category.getId() != null && category.getName() != null
                                && !"all".equals(category.getId())) categories.add(category);
                    }
                    loaded = true;
                    if ("all".equals(active().getId())) selected = "all";
                    renderGroups();
                } else failed = true;
                renderResults();
            }
            @Override public void onFailure(Call<List<Category>> call, Throwable error) {
                if (call == request && !call.isCanceled() && getView() != null) {
                    failed = true;
                    renderResults();
                }
            }
        });
    }

    private Category active() {
        for (Category category : categories) if (category.getId().equals(selected)) return category;
        return ALL;
    }

    private void renderGroups() {
        groups.removeAllViews();
        addGroup(ALL);
        for (Category category : categories) addGroup(category);
    }

    private void addGroup(Category category) {
        boolean current = category.getId().equals(selected);
        LinearLayout cell = tile(category, 44, current);
        cell.setBackgroundColor(current ? TINT : Color.TRANSPARENT);
        cell.setSelected(current);
        cell.setOnClickListener(v -> {
            selected = category.getId();
            search.setText("");
            hideKeyboard();
            renderGroups();
            renderResults();
        });
        groups.addView(cell, new LinearLayout.LayoutParams(-1, -2));
    }

    private void renderResults() {
        results.removeAllViews();
        String query = normalize(search.getText().toString().trim());
        clear.setVisibility(search.length() == 0 ? View.GONE : View.VISIBLE);
        resultScroll.scrollTo(0, 0);
        if (!loaded) {
            results.addView(label(failed ? "Không tải được danh mục" : "Đang tải danh mục…", 16, INK, true));
            if (failed) action("Thử lại", this::load);
            return;
        }
        if (!query.isEmpty()) {
            results.addView(label("Kết quả tìm kiếm", 17, INK, true));
            List<Category> matches = new ArrayList<>();
            for (Category category : categories) if (normalize(category.getName()).contains(query)) matches.add(category);
            if (matches.isEmpty()) {
                results.addView(label("Không tìm thấy danh mục phù hợp", 15, INK, false));
                action("Xóa tìm kiếm", () -> search.setText(""));
            } else grid(matches);
            return;
        }

        Category category = active();
        results.addView(label("all".equals(category.getId()) ? "Tất cả danh mục" : category.getName(), 18, INK, true));
        if ("all".equals(category.getId())) {
            grid(categories);
            action("Xem tất cả sản phẩm", () -> open(category));
        } else {
            grid(java.util.Collections.singletonList(category));
            action("Xem tất cả " + category.getName().toLowerCase(new Locale("vi")), () -> open(category));
        }
    }

    private void grid(List<Category> items) {
        LinearLayout row = null;
        for (int index = 0; index < items.size(); index++) {
            if (index % 2 == 0) {
                row = new LinearLayout(requireContext());
                results.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            Category category = items.get(index);
            LinearLayout cell = tile(category, 60, false);
            cell.setOnClickListener(v -> open(category));
            row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1));
        }
        if (row != null && items.size() % 2 == 1) row.addView(new View(requireContext()), new LinearLayout.LayoutParams(0, 1, 1));
    }

    private void open(Category category) {
        MainActivity activity = (MainActivity) requireActivity();
        Intent intent = new Intent(activity, CategoryProductsActivity.class)
                .putExtra("category_id", category.getId());
        close(() -> activity.startActivity(intent));
    }

    private LinearLayout tile(Category category, int size, boolean active) {
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(6), dp(10), dp(6), dp(10));
        ImageView image = new ImageView(requireContext());
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int fallback = "all".equals(category.getId()) ? R.drawable.ic_vinmark_grid : R.drawable.ic_vinmark_image;
        Glide.with(this).load(category.getImageUrl()).fitCenter().placeholder(fallback)
                .fallback(fallback).error(fallback).into(image);
        tile.addView(image, new LinearLayout.LayoutParams(dp(size), dp(size)));
        TextView text = label(category.getName(), 14, active ? GREEN : INK, active);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, dp(5), 0, 0);
        text.setMaxLines(2);
        text.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tile.addView(text);
        return tile;
    }

    private void action(String title, Runnable click) {
        TextView view = label(title, 15, GREEN, true);
        view.setMinHeight(dp(48));
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(8), dp(8), dp(8), dp(8));
        view.setBackground(surface(TINT, 10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        results.addView(view, params);
        view.setOnClickListener(v -> click.run());
    }

    private LinearLayout headerButton(String title, int icon, Runnable click) {
        LinearLayout button = column();
        button.setGravity(Gravity.CENTER);
        button.setBackground(surface(0x24ffffff, 8));
        ImageView image = new ImageView(requireContext());
        image.setImageResource(icon);
        image.setColorFilter(Color.WHITE);
        button.addView(image, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView text = label(title, 12, Color.WHITE, true);
        text.setGravity(Gravity.CENTER);
        button.addView(text);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    private LinearLayout.LayoutParams headerParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(68), dp(52));
        params.rightMargin = dp(6);
        return params;
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd');
    }

    private GradientDrawable surface(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(requireContext());
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    private LinearLayout column() {
        LinearLayout view = new LinearLayout(requireContext());
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("group", selected);
        if (search != null) state.putString("query", search.getText().toString());
    }

    @Override public void onDestroyView() {
        if (request != null) request.cancel();
        if (panel != null) panel.animate().cancel();
        super.onDestroyView();
    }
}
