package com.project.muse_android.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatButton;
import androidx.core.view.ViewCompat;

import com.project.muse_android.R;

public final class VinmarkUi {
    public static final int PAPER = 0xfff5f7f2;
    public static final int INK = 0xff19291e;
    public static final int MUTED = 0xff536357;
    public static final int FOREST = 0xff476900;
    public static final int LEAF = 0xffedf5df;
    public static final int LINE = 0xffe1e8dc;
    public static final int ERROR = 0xffa62620;
    public static final int GUTTER = 16;
    public static final int RADIUS = 14;
    public static final int TOUCH = 48;

    private VinmarkUi() {}

    public static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    public static GradientDrawable shape(Context context, int color, int radius, boolean border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(context, radius));
        if (border) shape.setStroke(dp(context, 1), LINE);
        return shape;
    }

    public static RippleDrawable surface(Context context, int fill, boolean border) {
        return new RippleDrawable(ColorStateList.valueOf(0x20476900),
                shape(context, fill, RADIUS, border), null);
    }

    public static AppCompatButton button(Context context, String title, boolean primary, Runnable click) {
        AppCompatButton button = new AppCompatButton(context);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextSize(15);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinHeight(dp(context, TOUCH));
        button.setMinimumHeight(dp(context, TOUCH));
        button.setPadding(dp(context, 16), dp(context, 8), dp(context, 16), dp(context, 8));
        button.setTextColor(new ColorStateList(new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{MUTED, primary ? Color.WHITE : FOREST}));
        GradientDrawable disabled = shape(context, LINE, RADIUS, false);
        android.graphics.drawable.StateListDrawable states = new android.graphics.drawable.StateListDrawable();
        states.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        states.addState(new int[0], surface(context, primary ? FOREST : LEAF, false));
        button.setBackground(states);
        button.setOnClickListener(v -> click.run());
        return button;
    }

    public static LinearLayout toolbar(Context context, String title, Runnable onBack) {
        return toolbar(context, title, onBack, onBack != null);
    }

    public static LinearLayout toolbar(Context context, String title, Runnable onBack, boolean showBack) {
        LinearLayout row = new LinearLayout(context);
        row.setBackgroundColor(Color.WHITE);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(context, 56));
        if (onBack != null) {
            ImageButton back = new ImageButton(context);
            back.setBackground(surface(context, Color.WHITE, false));
            back.setScaleType(ImageView.ScaleType.CENTER);
            back.setImageResource(R.drawable.ic_vinmark_chevron);
            back.setRotation(90);
            back.setColorFilter(FOREST);
            back.setContentDescription("Quay lại");
            back.setOnClickListener(v -> onBack.run());
            back.setVisibility(showBack ? View.VISIBLE : View.GONE);
            row.addView(back, new LinearLayout.LayoutParams(dp(context, 52), dp(context, TOUCH)));
        }
        TextView label = new TextView(context);
        label.setText(title);
        label.setTextColor(INK);
        label.setTextSize(showBack ? 19 : 24);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setPadding(dp(context, onBack == null ? GUTTER : 4), dp(context, 8),
                dp(context, GUTTER), dp(context, 8));
        ViewCompat.setAccessibilityHeading(label, true);
        row.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    public static void topInset(View header) {
        ViewCompat.setOnApplyWindowInsetsListener(header, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.statusBars()
                            | androidx.core.view.WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
    }

    public static void greenToolbar(LinearLayout toolbar) {
        toolbar.setBackgroundColor(FOREST);
        for (int i = 0; i < toolbar.getChildCount(); i++) {
            View child = toolbar.getChildAt(i);
            if (child instanceof ImageButton) {
                child.setBackground(surface(toolbar.getContext(), FOREST, false));
                ((ImageButton) child).setColorFilter(Color.WHITE);
            } else if (child instanceof TextView) {
                ((TextView) child).setTextColor(Color.WHITE);
            }
        }
    }

    public static int catalogColumns(Context context) {
        return context.getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2;
    }
}
