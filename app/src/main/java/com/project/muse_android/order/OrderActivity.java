package com.project.muse_android.order;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.project.adapters.OrderAdapter;
import com.project.adapters.ProductAdapter;
import com.project.models.Order;
import com.project.models.Product;
import com.project.muse_android.R;
import com.project.muse_android.databinding.ActivityOrderBinding;
import com.project.network.ApiClient;
import com.project.network.ApiResponse;
import com.project.utils.SessionManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import androidx.core.widget.NestedScrollView;

public class OrderActivity extends AppCompatActivity {

    private ActivityOrderBinding binding;
    private OrderAdapter orderAdapter;
    private List<Order> allOrders = new ArrayList<>();
    private List<Order> filteredOrders = new ArrayList<>();

    private final androidx.activity.result.ActivityResultLauncher<Intent> reviewLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    fetchOrders(); // Refresh to see updated "Đã đánh giá"
                }
            });

    private ProductAdapter suggestionAdapter;
    private List<Product> suggestionList = new ArrayList<>();
    private List<Product> allSuggestionProducts = new ArrayList<>();
    private final int suggestionPageSize = 10;

    private String currentStatus = "ALL";
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (com.project.network.HomeApiClient.usesVinmarkCatalog()) {
            Intent intent = new Intent(this, com.project.muse_android.main.MainActivity.class)
                    .putExtra("open_orders", true)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        binding = ActivityOrderBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        sessionManager = new SessionManager(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        setupOrderRecyclerView();
        setupTabs();
        setupSuggestionRecyclerView();
        
        loadSuggestions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding == null) return;
        fetchOrders();
    }

    private void setupOrderRecyclerView() {
        orderAdapter = new OrderAdapter(this, filteredOrders);
        orderAdapter.setOnReviewClickListener(order -> {
            Intent intent = new Intent(this, com.project.muse_android.product.WriteReviewActivity.class);
            intent.putExtra("order", order);
            reviewLauncher.launch(intent);
        });
        binding.rvOrders.setLayoutManager(new LinearLayoutManager(this));
        binding.rvOrders.setAdapter(orderAdapter);
    }

    private void setupTabs() {
        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSearch.setOnClickListener(v -> Toast.makeText(this, "Tìm kiếm", Toast.LENGTH_SHORT).show());

        binding.tabAll.setOnClickListener(v -> filterOrders("ALL"));
        binding.tabPending.setOnClickListener(v -> filterOrders("Đang xử lý"));
        binding.tabProcessing.setOnClickListener(v -> filterOrders("Đã xác nhận"));
        binding.tabShipping.setOnClickListener(v -> filterOrders("Đang giao"));
        binding.tabDelivered.setOnClickListener(v -> filterOrders("Đã giao"));
        binding.tabReturned.setOnClickListener(v -> filterOrders("Trả hàng"));
        binding.tabCancelled.setOnClickListener(v -> filterOrders("Đã hủy"));
        
        // Default select All
        filterOrders("ALL");
    }

    private void filterOrders(String status) {
        currentStatus = status;
        
        // Update UI Tabs
        resetTabStyles();
        if (status.equals("ALL")) setTabSelected(binding.tabAll);
        else if (status.equalsIgnoreCase("Đang xử lý") || status.equalsIgnoreCase("PENDING")) setTabSelected(binding.tabPending);
        else if (status.equalsIgnoreCase("Đã xác nhận") || status.equalsIgnoreCase("PROCESSING")) setTabSelected(binding.tabProcessing);
        else if (status.equalsIgnoreCase("Đang giao") || status.equalsIgnoreCase("SHIPPING")) setTabSelected(binding.tabShipping);
        else if (status.equalsIgnoreCase("Đã giao") || status.equalsIgnoreCase("DELIVERED") || status.equalsIgnoreCase("COMPLETED")) setTabSelected(binding.tabDelivered);
        else if (status.equalsIgnoreCase("Trả hàng") || status.equalsIgnoreCase("RETURNED")) setTabSelected(binding.tabReturned);
        else if (status.equalsIgnoreCase("Đã hủy") || status.equalsIgnoreCase("CANCELLED")) setTabSelected(binding.tabCancelled);

        // Filter Logic
        filteredOrders.clear();
        if (status.equals("ALL")) {
            filteredOrders.addAll(allOrders);
        } else {
            for (Order o : allOrders) {
                String orderStatus = o.getStatus();
                if (status.equalsIgnoreCase(orderStatus)) {
                    filteredOrders.add(o);
                } else {
                    // Map groups
                    if (status.equalsIgnoreCase("Đang xử lý") && orderStatus.equalsIgnoreCase("PENDING")) filteredOrders.add(o);
                    else if (status.equalsIgnoreCase("Đã xác nhận") && orderStatus.equalsIgnoreCase("PROCESSING")) filteredOrders.add(o);
                    else if (status.equalsIgnoreCase("Đang giao") && orderStatus.equalsIgnoreCase("SHIPPING")) filteredOrders.add(o);
                    else if (status.equalsIgnoreCase("Đã giao") && (orderStatus.equalsIgnoreCase("DELIVERED") || orderStatus.equalsIgnoreCase("COMPLETED"))) filteredOrders.add(o);
                    else if (status.equalsIgnoreCase("Trả hàng") && (orderStatus.equalsIgnoreCase("RETURNED") || orderStatus.contains("trả hàng") || orderStatus.contains("Trả hàng"))) filteredOrders.add(o);
                    else if (status.equalsIgnoreCase("Đã hủy") && orderStatus.equalsIgnoreCase("CANCELLED")) filteredOrders.add(o);
                }
            }
        }
        orderAdapter.notifyDataSetChanged();
    }

    private void resetTabStyles() {
        TextView[] tabs = {binding.tabAll, binding.tabPending, binding.tabProcessing, binding.tabShipping, binding.tabDelivered, binding.tabReturned, binding.tabCancelled};
        for (TextView t : tabs) {
            t.setBackground(null);
            t.setTextColor(android.graphics.Color.BLACK);
            t.setTypeface(null, android.graphics.Typeface.NORMAL);
        }
    }

    private void setTabSelected(TextView tab) {
        tab.setBackgroundResource(R.drawable.bg_order_tab_selected);
        tab.setTextColor(android.graphics.Color.WHITE);
        tab.setTypeface(null, android.graphics.Typeface.BOLD);
    }

    private void setupSuggestionRecyclerView() {
        suggestionAdapter = new ProductAdapter(suggestionList, ProductAdapter.TYPE_VERTICAL, product -> {
            android.content.Intent intent = new android.content.Intent(this, com.project.muse_android.product.ProductDetailActivity.class);
            intent.putExtra("product_id", product.getId());
            startActivity(intent);
        });
        binding.rvOrderSuggestions.setLayoutManager(new GridLayoutManager(this, 2));
        binding.rvOrderSuggestions.setAdapter(suggestionAdapter);

        binding.nestedScrollView.setOnScrollChangeListener((NestedScrollView.OnScrollChangeListener) (v, scrollX, scrollY, oldScrollX, oldScrollY) -> {
            View child = v.getChildAt(0);
            if (child != null && scrollY >= (child.getMeasuredHeight() - v.getMeasuredHeight() - 200)) {
                loadMoreSuggestions();
            }
        });
    }

    private void fetchOrders() {
        String userId = sessionManager.getUserId();
        if (userId == null) {
            Toast.makeText(this, "Vui lòng đăng nhập để xem đơn hàng", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.rvOrders.setVisibility(View.GONE);
        
        Call<List<Order>> orders = ApiClient.INSTANCE.getInstance().getMyOrders(userId);
        orders.enqueue(new Callback<List<Order>>() {
            @Override
            public void onResponse(@NonNull Call<List<Order>> call, @NonNull Response<List<Order>> response) {
                binding.rvOrders.setVisibility(View.VISIBLE);
                android.util.Log.d("OrderActivity", "Response code: " + response.code());
                if (response.isSuccessful() && response.body() != null) {
                    allOrders.clear();
                    allOrders.addAll(response.body());
                    android.util.Log.d("OrderActivity", "Orders count: " + allOrders.size());
                    filterOrders(currentStatus);
                } else {
                    String errorMsg = response.code() == 401
                            ? "Phiên Vinmark đã hết hạn. Vui lòng đăng nhập lại."
                            : "Không thể lấy danh sách đơn hàng";
                    if (response.errorBody() != null) {
                        try {
                            String errorStr = response.errorBody().string();
                            android.util.Log.e("OrderActivity", "Error body: " + errorStr);
                            errorMsg += ": " + errorStr;
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                    Toast.makeText(OrderActivity.this, errorMsg, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Order>> call, @NonNull Throwable t) {
                binding.rvOrders.setVisibility(View.VISIBLE);
                android.util.Log.e("OrderActivity", "Fetch orders failed", t);
                Toast.makeText(OrderActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadSuggestions() {
        ApiClient.INSTANCE.getInstance().getProducts().enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(@NonNull Call<List<Product>> call, @NonNull Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    allSuggestionProducts.clear();
                    allSuggestionProducts.addAll(response.body());
                    
                    suggestionList.clear();
                    int initialLimit = Math.min(suggestionPageSize, allSuggestionProducts.size());
                    for (int i = 0; i < initialLimit; i++) {
                        suggestionList.add(allSuggestionProducts.get(i));
                    }
                    suggestionAdapter.notifyDataSetChanged();
                }
            }
            @Override
            public void onFailure(@NonNull Call<List<Product>> call, @NonNull Throwable t) {}
        });
    }

    private void loadMoreSuggestions() {
        if (suggestionList.size() >= allSuggestionProducts.size()) {
            return;
        }
        int start = suggestionList.size();
        int end = Math.min(start + suggestionPageSize, allSuggestionProducts.size());
        for (int i = start; i < end; i++) {
            suggestionList.add(allSuggestionProducts.get(i));
        }
        suggestionAdapter.notifyDataSetChanged();
    }
}


