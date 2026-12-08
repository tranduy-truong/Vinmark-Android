package com.project.muse_android.order;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;
import androidx.core.content.ContextCompat;
import com.bumptech.glide.Glide;
import com.project.models.Order;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import java.text.NumberFormat;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

final class VinmarkOrderUi {
    static final int PAGE = VinmarkUi.PAPER;
    static final int WHITE = 0xffffffff;
    static final int INK = VinmarkUi.INK;
    static final int MUTED = VinmarkUi.MUTED;
    static final int LINE = VinmarkUi.LINE;
    final Context context;
    final int green;

    VinmarkOrderUi(Context context) {
        this.context = context;
        green = ContextCompat.getColor(context, R.color.vinmark_green_dark);
    }

    int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    TextView label(String value, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    GradientDrawable background(int color, int radius, boolean border) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (border) drawable.setStroke(dp(1), LINE);
        return drawable;
    }

    LinearLayout card(LinearLayout parent) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(background(WHITE, 16, true));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(10);
        parent.addView(card, params);
        return card;
    }

    TextView action(String title, Runnable click) {
        return VinmarkUi.button(context, title, true, click);
    }

    void divider(LinearLayout parent) {
        android.view.View line = new android.view.View(context);
        line.setBackgroundColor(LINE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.setMargins(0, dp(10), 0, dp(10));
        parent.addView(line, params);
    }

    void product(LinearLayout parent, Order.OrderItem item, boolean detail) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setPadding(dp(4), dp(4), dp(4), dp(4));
        image.setBackground(background(WHITE, 8, true));
        row.addView(image, new LinearLayout.LayoutParams(dp(64), dp(64)));
        Glide.with(image).load(item.getImage()).fitCenter()
                .placeholder(R.drawable.ic_vinmark_image)
                .fallback(R.drawable.ic_vinmark_image)
                .error(R.drawable.ic_vinmark_image).into(image);
        LinearLayout text = column();
        text.setPadding(dp(12), 0, 0, 0);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        TextView name = label(item.getName(), 15, INK, true);
        if (!detail) {
            name.setMaxLines(2);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        }
        text.addView(name);
        text.addView(label(item.isGift() ? "Quà tặng giá 0đ · ×" + item.getQuantity()
                : money(item.getPrice()) + " ×" + item.getQuantity(), 14, item.isGift() ? green : MUTED, item.isGift()));
        if (detail && !item.isGift()) text.addView(label("Thành tiền " + money(item.getPrice() * item.getQuantity()), 14, green, true));
        parent.addView(row);
    }

    TextView statusBadge(Order order) {
        String code = status(order);
        int color = green;
        int surface = VinmarkUi.LEAF;
        if (code.equals("cancelled")) {
            color = 0xffa12535;
            surface = 0xffffeef0;
        } else if (code.equals("pending")) {
            color = 0xff795000;
            surface = 0xfffff3d8;
        } else if (code.equals("processing") || code.equals("shipping")) {
            color = 0xff245777;
            surface = 0xffeaf4fa;
        }
        TextView badge = label(statusLabel(code), 12, color, true);
        badge.setPadding(dp(10), dp(5), dp(10), dp(5));
        badge.setBackground(background(surface, 18, false));
        return badge;
    }

    static String money(double value) {
        return NumberFormat.getCurrencyInstance(new Locale("vi", "VN")).format(value);
    }

    static List<Order.OrderItem> items(Order order) {
        return order.getItems() == null ? Collections.emptyList() : order.getItems();
    }

    static String status(Order order) {
        String value = order.getStatus();
        if (value == null) return "";
        String code = value.toLowerCase(Locale.ROOT);
        if (code.equals("canceled")) return "cancelled";
        if (code.equals("shipped")) return "shipping";
        return code;
    }

    static String statusLabel(String code) {
        switch (code) {
            case "pending": return "Chờ xác nhận";
            case "processing": return "Đang xử lý";
            case "shipping": return "Đang giao";
            case "completed": return "Hoàn thành";
            case "cancelled": return "Đã hủy";
            default: return code.isEmpty() ? "Chưa rõ trạng thái" : code;
        }
    }
}
