package com.project.muse_android.cart;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;

final class VinmarkQuantityStepper extends LinearLayout {
    private final ImageButton minus;
    private final ImageButton plus;
    private final TextView count;

    VinmarkQuantityStepper(Context context, Runnable decrease, Runnable increase) {
        super(context);
        setGravity(Gravity.CENTER_VERTICAL);
        minus = control(R.drawable.ic_vinmark_minus, "Giảm số lượng", decrease);
        count = new TextView(context);
        count.setTextColor(VinmarkUi.INK);
        count.setTextSize(16);
        count.setGravity(Gravity.CENTER);
        addView(count, new LayoutParams(dp(42), dp(44)));
        plus = control(R.drawable.ic_vinmark_plus, "Tăng số lượng", increase);
    }

    void render(int quantity, boolean canDecrease, boolean canIncrease) {
        count.setText(String.valueOf(quantity));
        minus.setEnabled(canDecrease);
        plus.setEnabled(canIncrease);
    }

    private ImageButton control(int icon, String description, Runnable action) {
        ImageButton button = new ImageButton(getContext());
        button.setImageResource(icon);
        button.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        button.setContentDescription(description);
        button.setImageTintList(new ColorStateList(
                new int[][]{{-android.R.attr.state_enabled}, {}}, new int[]{0xff778371, VinmarkUi.FOREST}));
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(0xfff3f7ed);
        surface.setCornerRadius(dp(9));
        surface.setStroke(dp(1), 0xffdbe5d7);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                ColorStateList.valueOf(0x22476900), surface, null));
        button.setOnClickListener(v -> action.run());
        addView(button, new LayoutParams(dp(44), dp(44)));
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
