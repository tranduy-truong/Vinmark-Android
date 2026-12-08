package com.project.muse_android.order;

import android.os.Bundle;
import android.view.Gravity;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import com.project.models.Order;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.product.VinmarkReviewDialog;
import com.project.network.HomeApiClient;
import java.util.List;
import retrofit2.*;

public class VinmarkOrderDetailActivity extends AppCompatActivity {
    static final String ORDER_ID = "vinmark_order_id";
    private VinmarkOrderUi ui;
    private LinearLayout content;
    private String orderId;
    private Call<List<Order>> request;
    private boolean cancelling;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        orderId = getIntent().getStringExtra(ORDER_ID);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        ui = new VinmarkOrderUi(this);
        LinearLayout root = ui.column();
        root.setBackgroundColor(VinmarkOrderUi.PAGE);
        LinearLayout header = VinmarkUi.toolbar(this, "Chi tiết đơn hàng", this::finish);
        root.addView(header);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(0, bars.top, 0, 0);
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
        ScrollView scroll = new ScrollView(this);
        content = ui.column();
        content.setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(16));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        String auth = HomeApiClient.catalogAuthorization(this);
        if (auth == null || orderId == null) {
            state("Không thể mở đơn hàng. Hãy kiểm tra phiên đăng nhập.", false);
            return;
        }
        if (request != null) request.cancel();
        state("Đang tải đơn hàng…", false);
        request = HomeApiClient.getCatalogApiService().getOrders(auth);
        request.enqueue(new Callback<List<Order>>() {
            @Override public void onResponse(Call<List<Order>> call, Response<List<Order>> response) {
                if (call != request || isFinishing() || isDestroyed()) return;
                if (response.code() == 401) {
                    state("Phiên Vinmark đã hết hạn. Hãy đăng nhập lại.", false);
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    for (Order order : response.body()) {
                        if (orderId.equals(order.getId())) {
                            render(order);
                            return;
                        }
                    }
                    state("Không tìm thấy đơn hàng", false);
                } else state("Không tải được chi tiết đơn hàng", true);
            }
            @Override public void onFailure(Call<List<Order>> call, Throwable error) {
                if (call == request && !call.isCanceled() && !isFinishing() && !isDestroyed()) {
                    state("Không tải được chi tiết đơn hàng", true);
                }
            }
        });
    }

    private void state(String message, boolean retry) {
        content.removeAllViews();
        ui.card(content).addView(ui.label(message, 16, VinmarkOrderUi.INK, true));
        if (retry) content.addView(ui.action("Thử lại", this::load));
    }

    private void render(Order order) {
        content.removeAllViews();
        LinearLayout summary = ui.card(content);
        summary.setBackground(ui.background(VinmarkUi.LEAF, 16, false));
        TextView number = ui.label("Đơn #" + order.getId(), 24, VinmarkOrderUi.INK, true);
        ViewCompat.setAccessibilityHeading(number, true);
        summary.addView(number);
        TextView badge = ui.statusBadge(order);
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(-2, -2);
        badgeParams.topMargin = ui.dp(8);
        summary.addView(badge, badgeParams);
        pair(summary, "Tổng tiền", VinmarkOrderUi.money(order.getTotalPrice()), true);
        field(summary, order.getCreatedAt());
        field(summary, order.getCancellationReason());

        LinearLayout delivery = section("Thông tin nhận hàng", R.drawable.ic_vinmark_pin);
        field(delivery, order.getCustomerName());
        field(delivery, order.getPhone());
        field(delivery, order.getAddress());

        LinearLayout products = section("Sản phẩm trong đơn", R.drawable.ic_vinmark_cart);
        for (Order.OrderItem item : VinmarkOrderUi.items(order)) {
            ui.divider(products);
            ui.product(products, item, true);
        }

        LinearLayout payment = section("Thanh toán", R.drawable.ic_vinmark_orders);
        if (order.getDiscountAmount() > 0) {
            pair(payment, "Mã " + order.getDiscountCode(), "−" + VinmarkOrderUi.money(order.getDiscountAmount()), false);
        }
        boolean canContinue = false;
        String method = order.getPaymentMethod();
        if (method != null && !method.isEmpty()) {
            boolean cash = "cash".equalsIgnoreCase(method) || "cod".equalsIgnoreCase(method);
            boolean transfer = "payos".equalsIgnoreCase(method);
            pair(payment, "Phương thức", cash ? "Thanh toán khi nhận hàng (COD)"
                    : transfer ? "Chuyển khoản ngân hàng" : method, false);
            String status = order.getPaymentStatus();
            if (cash || transfer) {
                String label;
                if ("completed".equals(status)) label = "Đã thanh toán";
                else if ("cancelled".equals(status) || "failed".equals(status)) label = "Đã hủy thanh toán";
                else if ("expired".equals(status)) label = "Mã QR đã hết hạn";
                else label = cash ? "Chưa thanh toán" : "Đang chờ chuyển khoản";
                pair(payment, "Trạng thái", label, false);
            }
            if (cash && "pending".equals(status)) {
                pair(payment, "Trả khi nhận hàng", VinmarkOrderUi.money(order.getTotalPrice()), false);
            }
            canContinue = transfer && ("pending".equals(status) || "expired".equals(status));
        }
        if (canContinue) content.addView(ui.action("Tiếp tục thanh toán", () ->
                startActivity(VinmarkPaymentActivity.intentFromOrderDetail(this, orderId))));
        if (VinmarkReviewDialog.canReview(order)) {
            content.addView(ui.action("Viết đánh giá", () -> VinmarkReviewDialog.show(this, order, this::load)));
        }
        if (order.canCancel()) {
            TextView cancel = ui.label("Hủy đơn", 15, VinmarkUi.ERROR, true);
            cancel.setGravity(Gravity.CENTER);
            cancel.setMinHeight(ui.dp(48));
            cancel.setBackground(VinmarkUi.surface(this, VinmarkOrderUi.PAGE, false));
            cancel.setOnClickListener(v -> confirmCancellation(order));
            content.addView(cancel);
        }
    }

    private LinearLayout section(String title, int icon) {
        LinearLayout card = ui.card(content);
        TextView heading = ui.label(title, 17, VinmarkOrderUi.INK, true);
        heading.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        heading.setCompoundDrawablePadding(ui.dp(8));
        card.addView(heading);
        return card;
    }

    private void field(LinearLayout parent, String value) {
        if (value == null || value.trim().isEmpty()) return;
        TextView text = ui.label(value, 15, VinmarkOrderUi.MUTED, false);
        text.setPadding(0, ui.dp(6), 0, 0);
        parent.addView(text);
    }

    private void pair(LinearLayout parent, String name, String value, boolean total) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, ui.dp(8), 0, 0);
        row.addView(ui.label(name, 14, VinmarkOrderUi.MUTED, total),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView amount = ui.label(value, total ? 18 : 14, total ? ui.green : VinmarkOrderUi.INK, total);
        amount.setGravity(Gravity.END);
        row.addView(amount, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(row);
    }

    private void confirmCancellation(Order order) {
        if (cancelling) return;
        new MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_Vinmark_Review)
                .setTitle("Hủy đơn #" + order.getId() + "?")
                .setMessage("Đơn sẽ chuyển sang trạng thái Đã hủy.")
                .setNegativeButton("Giữ đơn", null)
                .setPositiveButton("Xác nhận hủy", (dialog, which) -> cancelOrder(order))
                .show();
    }

    private void cancelOrder(Order order) {
        String auth = HomeApiClient.catalogAuthorization(this);
        if (auth == null || cancelling) return;
        cancelling = true;
        HomeApiClient.getCatalogApiService().cancelOrder(auth, order.getId()).enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                afterCancellation(response.isSuccessful() ? "Đã hủy đơn" : "Không hủy được đơn. Hãy kiểm tra trạng thái.");
            }
            @Override public void onFailure(Call<JsonObject> call, Throwable error) {
                afterCancellation("Chưa nhận được kết quả. Hãy kiểm tra trạng thái đơn.");
            }
        });
    }

    private void afterCancellation(String message) {
        cancelling = false;
        if (isFinishing() || isDestroyed()) return;
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        load();
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        super.onDestroy();
    }
}
