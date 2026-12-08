package com.project.muse_android.product;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.appcompat.widget.AppCompatRadioButton;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class VinmarkCatalogSheet {
    private static final int BORDER = VinmarkUi.LINE;
    private static final int FIELD = 0xfff6f8f4;
    private final Activity activity;
    private final BottomSheetDialog dialog;
    private final Context context;
    private final LinearLayout form;
    private final MaterialButton reset;
    private final MaterialButton apply;
    private final int green;
    private final int ink;
    private final int muted;
    private final int tint;

    private VinmarkCatalogSheet(Activity activity, String title) {
        this.activity = activity;
        dialog = new BottomSheetDialog(activity, R.style.ThemeOverlay_Vinmark_Catalog);
        context = dialog.getContext();
        green = ContextCompat.getColor(context, R.color.vinmark_green_dark);
        ink = ContextCompat.getColor(context, R.color.vinmark_ink);
        muted = ContextCompat.getColor(context, R.color.vinmark_muted);
        tint = ContextCompat.getColor(context, R.color.vinmark_tint);

        LinearLayout root = column();
        root.setFocusableInTouchMode(true);
        View handle = new View(context);
        handle.setBackground(shape(BORDER, 2));
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(36), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.topMargin = dp(10);
        root.addView(handle, handleParams);

        TextView heading = text(title, 22, ink, true);
        heading.setPadding(dp(20), dp(13), dp(20), dp(11));
        ViewCompat.setAccessibilityHeading(heading, true);
        root.addView(heading);

        ScrollView scroll = new ScrollView(context);
        scroll.setClipToPadding(false);
        scroll.setPadding(dp(20), 0, dp(20), dp(12));
        form = column();
        scroll.addView(form);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1));

        View divider = new View(context);
        divider.setBackgroundColor(BORDER);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        LinearLayout actions = new LinearLayout(context);
        actions.setPadding(dp(20), dp(10), dp(20), dp(12));
        reset = button("Đặt lại", false);
        apply = button("Áp dụng", true);
        actions.addView(reset, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(0, -2, 1.4f);
        applyParams.setMarginStart(dp(10));
        actions.addView(apply, applyParams);
        root.addView(actions);
        WindowInsetsCompat hostInsets = ViewCompat.getRootWindowInsets(activity.getWindow().getDecorView());
        int hostBottom = hostInsets == null ? 0 : hostInsets.getInsetsIgnoringVisibility(
                WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.mandatorySystemGestures()).bottom;
        actions.setPadding(dp(20), dp(10), dp(20), dp(12) + hostBottom);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets nav = insets.getInsetsIgnoringVisibility(
                    WindowInsetsCompat.Type.navigationBars() | WindowInsetsCompat.Type.mandatorySystemGestures());
            actions.setPadding(dp(20), dp(10), dp(20), dp(12) + Math.max(hostBottom, nav.bottom));
            return insets;
        });
        dialog.setContentView(root);
        root.requestFocus();
    }

    static void showSort(Activity activity, VinmarkCatalogSelection.Sort selected,
                         Consumer<VinmarkCatalogSelection.Sort> onApply) {
        VinmarkCatalogSheet sheet = new VinmarkCatalogSheet(activity, "Sắp xếp theo");
        RadioGroup options = new RadioGroup(sheet.context);
        for (VinmarkCatalogSelection.Sort sort : VinmarkCatalogSelection.Sort.values()) {
            AppCompatRadioButton option = new AppCompatRadioButton(sheet.context);
            option.setId(View.generateViewId());
            option.setText(sort.label);
            option.setTag(sort);
            option.setTextSize(15);
            option.setTextColor(sheet.ink);
            option.setButtonTintList(sheet.checkedColors(sheet.green, sheet.muted));
            option.setMinHeight(sheet.dp(48));
            option.setPadding(sheet.dp(6), sheet.dp(3), 0, sheet.dp(3));
            options.addView(option, new RadioGroup.LayoutParams(-1, -2));
            if (sort == selected) options.check(option.getId());
        }
        sheet.form.addView(options);
        sheet.reset.setOnClickListener(v -> options.check(options.getChildAt(0).getId()));
        sheet.apply.setOnClickListener(v -> {
            View option = options.findViewById(options.getCheckedRadioButtonId());
            if (option != null) onApply.accept((VinmarkCatalogSelection.Sort) option.getTag());
            sheet.dialog.dismiss();
        });
        sheet.show();
    }

    static void showFilters(Activity activity, Map<String, String> availableUnits,
                            VinmarkCatalogSelection.Filters selected,
                            Consumer<VinmarkCatalogSelection.Filters> onApply) {
        VinmarkCatalogSheet sheet = new VinmarkCatalogSheet(activity, "Bộ lọc sản phẩm");
        AppCompatCheckBox inStock = new AppCompatCheckBox(sheet.context);
        inStock.setText("Chỉ hiện sản phẩm còn hàng");
        inStock.setTextSize(15);
        inStock.setTextColor(sheet.ink);
        inStock.setMinHeight(sheet.dp(48));
        inStock.setButtonTintList(sheet.checkedColors(sheet.green, sheet.muted));
        inStock.setChecked(selected.inStock);
        sheet.form.addView(inStock);

        ChipGroup units = sheet.chipGroup(false);
        if (!availableUnits.isEmpty()) {
            sheet.section("Đơn vị bán");
            availableUnits.forEach((key, label) -> sheet.addChip(units, label, key, selected.units.contains(key)));
            sheet.form.addView(units);
        }

        sheet.section("Giá mỗi đơn vị (₫)");
        LinearLayout prices = new LinearLayout(sheet.context);
        sheet.form.addView(prices);
        AppCompatEditText minPrice = sheet.priceField(prices, "Từ", "0", selected.minPrice, false);
        AppCompatEditText maxPrice = sheet.priceField(prices, "Đến", "Bất kỳ", selected.maxPrice, true);

        sheet.section("Đánh giá");
        ChipGroup ratings = sheet.chipGroup(true);
        sheet.addChip(ratings, "Tất cả", 0, selected.minRating == 0);
        for (int rating = 1; rating <= 5; rating++) {
            sheet.addChip(ratings, rating == 5 ? "5 sao" : "Từ " + rating + " sao", rating,
                    rating == selected.minRating);
        }
        sheet.form.addView(ratings);

        sheet.reset.setOnClickListener(v -> {
            inStock.setChecked(false);
            units.clearCheck();
            minPrice.setText("");
            maxPrice.setText("");
            minPrice.setError(null);
            maxPrice.setError(null);
            ratings.check(ratings.getChildAt(0).getId());
        });
        sheet.apply.setOnClickListener(v -> {
            Long min = price(minPrice);
            Long max = price(maxPrice);
            if (minPrice.getError() != null || maxPrice.getError() != null) return;
            if (min != null && max != null && min > max) {
                maxPrice.setError("Giá tối đa phải từ giá tối thiểu trở lên");
                maxPrice.requestFocus();
                return;
            }
            Set<String> selectedUnits = new HashSet<>();
            for (int id : units.getCheckedChipIds()) selectedUnits.add((String) units.findViewById(id).getTag());
            View rating = ratings.findViewById(ratings.getCheckedChipId());
            onApply.accept(new VinmarkCatalogSelection.Filters(selectedUnits, min, max, inStock.isChecked(),
                    rating == null ? 0 : (int) rating.getTag()));
            sheet.dialog.dismiss();
        });
        sheet.show();
    }

    private void show() {
        View decor = activity.getWindow().getDecorView();
        WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(decor);
        int top = insets == null ? 0 : insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
        if (decor.getHeight() > top + dp(24)) {
            dialog.getBehavior().setMaxHeight(decor.getHeight() - top - dp(24));
        }
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        }
        dialog.show();
    }

    private void section(String title) {
        TextView heading = text(title, 15, ink, true);
        heading.setPadding(0, dp(12), 0, dp(4));
        ViewCompat.setAccessibilityHeading(heading, true);
        form.addView(heading);
    }

    private ChipGroup chipGroup(boolean single) {
        ChipGroup group = new ChipGroup(context);
        group.setChipSpacingHorizontal(dp(8));
        group.setSingleSelection(single);
        group.setSelectionRequired(single);
        return group;
    }

    private void addChip(ChipGroup group, String title, Object value, boolean selected) {
        Chip chip = new Chip(context);
        chip.setId(View.generateViewId());
        chip.setText(title);
        chip.setTextSize(14);
        chip.setTag(value);
        chip.setCheckable(true);
        chip.setEnsureMinTouchTargetSize(true);
        chip.ensureAccessibleTouchTarget(dp(48));
        chip.setChipBackgroundColor(checkedColors(tint, Color.WHITE));
        chip.setChipStrokeColor(checkedColors(green, BORDER));
        chip.setChipStrokeWidth(dp(1));
        chip.setTextColor(checkedColors(green, ink));
        chip.setCheckedIconVisible(false);
        chip.setRippleColor(ColorStateList.valueOf(0x18476900));
        group.addView(chip);
        if (selected) group.check(chip.getId());
    }

    private AppCompatEditText priceField(LinearLayout row, String title, String hint, Long value, boolean last) {
        LinearLayout column = column();
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        if (last) params.setMarginStart(dp(10));
        row.addView(column, params);
        TextView label = text(title, 13, muted, false);
        column.addView(label);
        AppCompatEditText input = new AppCompatEditText(context);
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        input.setSingleLine();
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(18)});
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setImeOptions(last ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT);
        input.setMinHeight(dp(48));
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setTextSize(15);
        input.setTextColor(ink);
        input.setHintTextColor(muted);
        input.setHint(hint);
        GradientDrawable background = shape(FIELD, 10);
        background.setStroke(dp(1), BORDER);
        input.setBackground(background);
        if (value != null) input.setText(value.toString());
        column.addView(input, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    private static Long price(AppCompatEditText input) {
        input.setError(null);
        String value = input.getText().toString().trim();
        if (value.isEmpty()) return null;
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException error) {
            input.setError("Nhập giá bằng số");
            input.requestFocus();
            return null;
        }
    }

    private MaterialButton button(String title, boolean primary) {
        MaterialButton button = new MaterialButton(context);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setMinHeight(dp(48));
        button.setCornerRadius(dp(12));
        button.setBackgroundTintList(ColorStateList.valueOf(primary ? green : tint));
        button.setTextColor(primary ? Color.WHITE : green);
        button.setRippleColor(ColorStateList.valueOf(primary ? 0x33ffffff : 0x18476900));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        return button;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private ColorStateList checkedColors(int checked, int normal) {
        return new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{checked, normal});
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
