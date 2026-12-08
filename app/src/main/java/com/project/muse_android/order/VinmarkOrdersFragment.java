package com.project.muse_android.order;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import com.project.models.Order;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.auth.AuthActivity;
import com.project.network.HomeApiClient;
import java.util.*;
import retrofit2.*;

public class VinmarkOrdersFragment extends Fragment {
    private final List<Order> orders = new ArrayList<>();
    private VinmarkOrderUi ui;
    private LinearLayout chips;
    private LinearLayout content;
    private ScrollView scroll;
    private String filter = "";
    private int scrollY;
    private int chipsX;
    private HorizontalScrollView filters;
    private boolean loaded;
    private Call<List<Order>> request;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup parent, Bundle state) {
        if (state != null) {
            filter = state.getString("filter", "");
            scrollY = state.getInt("scroll");
            chipsX = state.getInt("chips");
        }
        ui = new VinmarkOrderUi(requireContext());
        LinearLayout root = ui.column();
        root.setBackgroundColor(VinmarkOrderUi.PAGE);
        LinearLayout header = VinmarkUi.toolbar(requireContext(), "Đơn hàng", null);
        VinmarkUi.topInset(header);
        root.addView(header);
        filters = new HorizontalScrollView(requireContext());
        filters.setHorizontalScrollBarEnabled(false);
        filters.setBackgroundColor(VinmarkOrderUi.WHITE);
        chips = new LinearLayout(requireContext());
        chips.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        filters.addView(chips);
        root.addView(filters);
        scroll = new ScrollView(requireContext());
        scroll.setFillViewport(true);
        content = ui.column();
        content.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        renderChips();
        if (loaded) renderOrders();
        return root;
    }

    @Override public void onResume() {
        super.onResume();
        fetch();
    }

    private void renderChips() {
        chips.removeAllViews();
        for (String code : new String[]{"", "pending", "processing", "shipping", "completed", "cancelled"}) {
            boolean selected = code.equals(filter);
            TextView chip = ui.label(code.isEmpty() ? "Tất cả" : VinmarkOrderUi.statusLabel(code),
                    14, selected ? VinmarkOrderUi.WHITE : VinmarkOrderUi.INK, true);
            chip.setGravity(Gravity.CENTER);
            chip.setSelected(selected);
            android.graphics.drawable.InsetDrawable surface = new android.graphics.drawable.InsetDrawable(
                    ui.background(selected ? ui.green : VinmarkUi.LEAF, 20, false), 0, ui.dp(6), 0, ui.dp(6));
            chip.setBackground(surface);
            chip.setPadding(ui.dp(12), 0, ui.dp(12), 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, ui.dp(48));
            params.rightMargin = ui.dp(6);
            chips.addView(chip, params);
            chip.setOnClickListener(v -> select(code));
        }
        filters.post(() -> { if (filters != null) filters.scrollTo(chipsX, 0); });
    }

    private void select(String code) {
        filter = code;
        scrollY = 0;
        chipsX = filters.getScrollX();
        renderChips();
        if (loaded) renderOrders();
    }

    private void fetch() {
        String auth = HomeApiClient.catalogAuthorization(requireContext());
        if (request != null) request.cancel();
        if (auth == null) {
            loaded = false;
            orders.clear();
            showState("Đăng nhập để xem đơn hàng", "Đăng nhập", () ->
                    startActivity(new Intent(requireContext(), AuthActivity.class).putExtra("from_checkout", true)));
            return;
        }
        if (!loaded) {
            content.setGravity(Gravity.TOP);
            content.removeAllViews();
            for (int i = 0; i < 3; i++) {
                LinearLayout skeleton = ui.card(content);
                for (int height : new int[]{16, 60, 16}) {
                    View bar = new View(requireContext());
                    bar.setBackground(ui.background(0xffe8eee4, 8, false));
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, ui.dp(height));
                    params.bottomMargin = ui.dp(8);
                    skeleton.addView(bar, params);
                }
            }
            content.setContentDescription("Đang tải đơn hàng");
        }
        request = HomeApiClient.getCatalogApiService().getOrders(auth);
        request.enqueue(new Callback<List<Order>>() {
            @Override public void onResponse(Call<List<Order>> call, Response<List<Order>> response) {
                if (call != request || getView() == null) return;
                if (response.code() == 401) {
                    new com.project.utils.SessionManager(requireContext()).clearInvalidVinmarkSession(auth.substring("Bearer ".length()));
                    fetch();
                } else if (response.isSuccessful() && response.body() != null) {
                    if (loaded) scrollY = scroll.getScrollY();
                    orders.clear();
                    orders.addAll(response.body());
                    loaded = true;
                    renderOrders();
                } else showError();
            }
            @Override public void onFailure(Call<List<Order>> call, Throwable error) {
                if (call == request && !call.isCanceled() && getView() != null) showError();
            }
        });
    }

    private void showError() {
        if (loaded && !orders.isEmpty()) {
            Toast.makeText(requireContext(), "Chưa thể làm mới đơn hàng", Toast.LENGTH_SHORT).show();
        } else showState("Không tải được đơn hàng", "Thử lại", this::fetch);
    }

    private void renderOrders() {
        content.removeAllViews();
        content.setContentDescription(null);
        content.setGravity(Gravity.TOP);
        for (Order order : orders) {
            if (filter.isEmpty() || filter.equals(VinmarkOrderUi.status(order))) addOrder(order);
        }
        if (content.getChildCount() == 0) {
            if (orders.isEmpty()) showState("Bạn chưa có đơn hàng nào", "Tiếp tục mua sắm",
                    () -> NavHostFragment.findNavController(this).navigate(R.id.navigation_home));
            else showState("Không có đơn hàng phù hợp", "Xóa bộ lọc", () -> select(""));
        } else scroll.post(() -> { if (scroll != null) scroll.scrollTo(0, scrollY); });
    }

    private void addOrder(Order order) {
        LinearLayout card = ui.card(content);
        LinearLayout header = new LinearLayout(requireContext());
        LinearLayout info = ui.column();
        info.addView(ui.label("Đơn #" + order.getId(), 16, VinmarkOrderUi.INK, true));
        if (order.getCreatedAt() != null) info.addView(ui.label(order.getCreatedAt(), 13, VinmarkOrderUi.MUTED, false));
        header.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(ui.statusBadge(order));
        card.addView(header);
        ui.divider(card);
        List<Order.OrderItem> items = VinmarkOrderUi.items(order);
        if (!items.isEmpty()) ui.product(card, items.get(0), false);
        if (items.size() > 1) card.addView(ui.label("+ " + (items.size() - 1) + " mặt hàng khác", 13, VinmarkOrderUi.MUTED, false));
        ui.divider(card);
        LinearLayout footer = new LinearLayout(requireContext());
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.addView(ui.label("Tổng tiền", 14, VinmarkOrderUi.MUTED, false),
                new LinearLayout.LayoutParams(0, -2, 1));
        footer.addView(ui.label(VinmarkOrderUi.money(order.getTotalPrice()), 16, ui.green, true));
        ImageView arrow = new ImageView(requireContext());
        arrow.setImageResource(R.drawable.ic_vinmark_chevron);
        arrow.setRotation(-90);
        footer.addView(arrow, new LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)));
        card.addView(footer);
        card.setFocusable(true);
        card.setOnClickListener(v -> startActivity(new Intent(requireContext(), VinmarkOrderDetailActivity.class)
                .putExtra(VinmarkOrderDetailActivity.ORDER_ID, order.getId())));
    }

    private void showState(String message, String action, Runnable click) {
        content.removeAllViews();
        content.setContentDescription(null);
        content.setGravity(Gravity.CENTER);
        ImageView icon = new ImageView(requireContext());
        icon.setImageResource(R.drawable.ic_vinmark_orders);
        content.addView(icon, new LinearLayout.LayoutParams(ui.dp(72), ui.dp(72)));
        TextView text = ui.label(message, 16, VinmarkOrderUi.INK, true);
        text.setGravity(Gravity.CENTER);
        text.setPadding(0, ui.dp(16), 0, ui.dp(16));
        content.addView(text);
        content.addView(ui.action(action, click));
    }

    @Override public void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("filter", filter);
        out.putInt("scroll", scroll == null ? scrollY : scroll.getScrollY());
        out.putInt("chips", filters == null ? chipsX : filters.getScrollX());
    }

    @Override public void onDestroyView() {
        scrollY = scroll.getScrollY();
        chipsX = filters.getScrollX();
        if (request != null) request.cancel();
        scroll = null;
        filters = null;
        chips = null;
        content = null;
        ui = null;
        super.onDestroyView();
    }
}


