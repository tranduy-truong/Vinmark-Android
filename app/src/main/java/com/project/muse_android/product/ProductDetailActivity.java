package com.project.muse_android.product;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.text.HtmlCompat;

import androidx.viewpager2.widget.ViewPager2;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import android.view.ViewGroup;
import android.view.LayoutInflater;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.Chip;
import com.project.adapters.VerticalProductAdapter;
import com.project.models.Category;
import com.project.models.Product;
import com.project.models.ProductVariant;
import com.project.models.ProductReview;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.main.MainActivity;
import com.project.muse_android.search.SearchActivity;
import com.project.muse_android.cart.ProductVariantBottomSheetFragment;
import com.project.muse_android.checkout.CheckoutActivity;
import com.project.adapters.ProductReviewAdapter;
import com.project.models.ReviewResponse;
import com.project.muse_android.databinding.ActivityProductDetailBinding;
import com.project.network.HomeApiClient;
import com.project.network.ApiService;
import com.project.network.HomeApiService;
import com.project.utils.ViewUtils;
import com.project.utils.WishlistManager;
import com.project.models.WishlistResponse;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import com.project.utils.CartManager;

public class ProductDetailActivity extends AppCompatActivity {

    private ActivityProductDetailBinding binding;
    private String productId;
    private Product currentProduct;
    private String selectedColor = "";
    private String selectedSize = "";
    private static final String BASE_URL = "https://server-testing-ymn9.onrender.com";

    private VerticalProductAdapter suggestedAdapter;
    private com.project.adapters.ProductAdapter vinmarkSuggestedAdapter;
    private final List<Product> suggestedProducts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Edge-to-edge support
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityProductDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Đẩy Header (nút Back) xuống dưới Status Bar và Bottom Bar lên trên Navigation Bar
        ViewUtils.applySystemBarsPadding(binding.header, true, false);
        ViewUtils.applySystemBarsPadding(binding.bottomBar, false, true);

        productId = getIntent().getStringExtra("product_id");
        if (isVinmarkProduct()) styleVinmarkDetail();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnSearch.setOnClickListener(v -> {
            startActivity(new Intent(this, SearchActivity.class));
        });
        binding.txtOriginalPrice.setPaintFlags(binding.txtOriginalPrice.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);

        binding.btnCart.setOnClickListener(v -> {
            if (isVinmarkProduct()) {
                openVinmarkCartTab();
                return;
            }
            android.content.Intent intent = new android.content.Intent(this, MainActivity.class);
            intent.putExtra("open_cart", true);
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        });

        if (productId != null) {
            loadProductDetail();
            if (isVinmarkProduct()) {
                binding.btnBuyNow.setText("Xem giỏ hàng");
                binding.btnToggleSizeGuide.setVisibility(View.GONE);
            }
            loadReviews();
            if (!isVinmarkProduct()) loadSuggestedProducts();
        } else {
            Toast.makeText(this, "Không tìm thấy mã sản phẩm", Toast.LENGTH_SHORT).show();
            finish();
        }

        setupSuggestedProducts();
        setupActionButtons();
        setupCollapsibleSections();
    }

    private void setupSuggestedProducts() {
        if (isVinmarkProduct()) {
            vinmarkSuggestedAdapter = new com.project.adapters.ProductAdapter(suggestedProducts,
                    com.project.adapters.ProductAdapter.TYPE_VINMARK_GRID, product -> {
                Intent intent = new Intent(this, ProductDetailActivity.class);
                intent.putExtra("product_id", product.getId());
                startActivity(intent);
            });
            vinmarkSuggestedAdapter.setBuyListener(product ->
                    com.project.muse_android.cart.VinmarkQuantitySheet.show(this, product, this::refreshCartBadge));
            vinmarkSuggestedAdapter.setOnFavoriteClickListener(product -> {
                if (new com.project.utils.SessionManager(this).getVinmarkToken() == null) {
                    Toast.makeText(this, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show();
                    return;
                }
                int position = suggestedProducts.indexOf(product);
                if (position < 0) return;
                product.setFavorite(!product.isFavorite());
                vinmarkSuggestedAdapter.notifyItemChanged(position);
                performFavoriteApiCall(product, position);
            });
            binding.rvSuggestedProducts.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(
                    this, VinmarkUi.catalogColumns(this)));
            binding.rvSuggestedProducts.setAdapter(vinmarkSuggestedAdapter);
            return;
        }
        suggestedAdapter = new VerticalProductAdapter(this, new VerticalProductAdapter.OnProductClickListener() {
            @Override
            public void onProductClick(Product product) {
                Intent intent = new Intent(ProductDetailActivity.this, ProductDetailActivity.class);
                intent.putExtra("product_id", product.get_id() != null ? product.get_id() : product.getId());
                startActivity(intent);
            }

            @Override
            public void onFavoriteClick(Product product, int position) {
                // For adapter items, we also need to refresh the adapter state
                com.project.utils.SessionManager sessionManager = new com.project.utils.SessionManager(ProductDetailActivity.this);
                if (!sessionManager.isLoggedIn()) {
                    Toast.makeText(ProductDetailActivity.this, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show();
                    return;
                }
                
                // Manual toggle for adapter item
                product.setFavorite(!product.isFavorite());
                suggestedAdapter.notifyItemChanged(position);
                
                // Perform API call via existing toggleFavorite but we need to avoid duplicate checks or state resets
                // Actually, let's call API directly or refactor toggleFavorite
                performFavoriteApiCall(product, position);
            }
        });
        binding.rvSuggestedProducts.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 2));
        binding.rvSuggestedProducts.setAdapter(suggestedAdapter);
    }

    private void openVinmarkCartTab() {
        startActivity(new Intent(this, com.project.muse_android.cart.VinmarkCartActivity.class));
    }

    private TextView cartBadge;
    private TextView stockBadge;
    private TextView productOffer;
    private View detailRetry;
    private Integer loadedReviewCount;

    @Override protected void onResume() {
        super.onResume();
        if (isVinmarkProduct()) refreshCartBadge();
    }

    private void refreshCartBadge() {
        if (cartBadge == null) return;
        com.project.muse_android.cart.VinmarkQuantitySheet.readCartCount(this, count -> {
            if (isFinishing() || isDestroyed()) return;
            cartBadge.setText(count > 99 ? "99+" : String.valueOf(count));
            cartBadge.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
            binding.btnCart.setContentDescription(count > 0 ? "Giỏ hàng, " + count + " sản phẩm" : "Giỏ hàng");
        });
    }

    private int dpVinmark(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void styleVinmarkDetail() {
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);
        binding.getRoot().setFitsSystemWindows(false);
        binding.header.setBackgroundColor(VinmarkUi.FOREST);
        binding.btnSearch.setVisibility(View.GONE);
        binding.btnBack.setImageResource(R.drawable.ic_vinmark_chevron);
        binding.btnBack.setRotation(90);
        binding.btnBack.setContentDescription("Quay lại");
        binding.btnCart.setImageResource(R.drawable.ic_vinmark_cart);
        for (ImageView icon : new ImageView[]{binding.btnBack, binding.btnCart}) {
            icon.setColorFilter(Color.WHITE);
            icon.getLayoutParams().width = dpVinmark(48);
            icon.getLayoutParams().height = dpVinmark(48);
            icon.setScaleType(ImageView.ScaleType.CENTER);
        }
        TextView title = new TextView(this);
        title.setText("Chi tiết sản phẩm");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        androidx.constraintlayout.widget.ConstraintLayout.LayoutParams titleParams =
                new androidx.constraintlayout.widget.ConstraintLayout.LayoutParams(0, -2);
        titleParams.startToEnd = R.id.btnBack;
        titleParams.endToStart = R.id.btnCart;
        titleParams.setMarginStart(dpVinmark(4));
        titleParams.topToTop = R.id.btnBack;
        titleParams.bottomToBottom = R.id.btnBack;
        binding.header.addView(title, titleParams);
        cartBadge = new TextView(this);
        cartBadge.setBackgroundResource(R.drawable.bg_vinmark_buy);
        cartBadge.setTextColor(VinmarkUi.FOREST);
        cartBadge.setTextSize(10);
        cartBadge.setGravity(android.view.Gravity.CENTER);
        cartBadge.setPadding(dpVinmark(4), 0, dpVinmark(4), 0);
        cartBadge.setVisibility(View.GONE);
        androidx.constraintlayout.widget.ConstraintLayout.LayoutParams badgeParams =
                new androidx.constraintlayout.widget.ConstraintLayout.LayoutParams(-2, dpVinmark(16));
        badgeParams.endToEnd = R.id.btnCart;
        badgeParams.topToTop = R.id.btnCart;
        binding.header.addView(cartBadge, badgeParams);
        styleVinmarkProductContent();
        styleVinmarkBuyBar();
    }

    private void styleVinmarkProductContent() {
        View gallery = (View) binding.viewPagerImages.getParent();
        ViewGroup.MarginLayoutParams frame = (ViewGroup.MarginLayoutParams) gallery.getLayoutParams();
        frame.height = dpVinmark(208);
        frame.setMargins(dpVinmark(16), dpVinmark(8), dpVinmark(16), 0);
        gallery.setLayoutParams(frame);
        gallery.setBackground(VinmarkUi.shape(this, Color.WHITE, 20, true));
        gallery.setClipToOutline(true);
        binding.nestedScrollView.setBackgroundColor(VinmarkUi.PAPER);
        binding.txtImageIndicator.setVisibility(View.GONE);
        binding.viewPagerImages.setBackgroundResource(R.drawable.ic_vinmark_image);

        LinearLayout info = (LinearLayout) binding.txtProductName.getParent();
        info.removeView(binding.txtProductName);
        info.addView(binding.txtProductName, 0);
        binding.txtProductName.setText("Đang tải sản phẩm…");
        binding.txtProductName.setTextColor(VinmarkUi.INK);
        binding.txtProductName.setTextSize(24);
        binding.txtProductName.setTypeface(null, android.graphics.Typeface.BOLD);
        binding.txtPrice.setTextColor(VinmarkUi.FOREST);
        binding.txtPrice.setTextSize(22);
        android.widget.RelativeLayout.LayoutParams priceParams =
                (android.widget.RelativeLayout.LayoutParams) binding.layoutPrice.getLayoutParams();
        priceParams.addRule(android.widget.RelativeLayout.START_OF, R.id.btnFavoriteDetail);
        priceParams.addRule(android.widget.RelativeLayout.ALIGN_PARENT_START);
        priceParams.setMarginEnd(dpVinmark(10));
        binding.layoutPrice.setLayoutParams(priceParams);
        stockBadge = new TextView(this);
        stockBadge.setTextSize(13);
        stockBadge.setTypeface(null, android.graphics.Typeface.BOLD);
        stockBadge.setPadding(dpVinmark(10), dpVinmark(5), dpVinmark(10), dpVinmark(5));
        stockBadge.setVisibility(View.GONE);
        LinearLayout.LayoutParams stockParams = new LinearLayout.LayoutParams(-2, -2);
        stockParams.topMargin = dpVinmark(6);
        info.addView(stockBadge, 2, stockParams);
        productOffer = new TextView(this);
        productOffer.setTextSize(14);
        productOffer.setTypeface(null, android.graphics.Typeface.BOLD);
        productOffer.setTextColor(VinmarkUi.ERROR);
        productOffer.setVisibility(View.GONE);
        info.addView(productOffer, 3, new LinearLayout.LayoutParams(-1, -2));
        detailRetry = VinmarkUi.button(this, "Thử lại", false, () -> {
            detailRetry.setVisibility(View.GONE);
            binding.txtProductName.setText("Đang tải sản phẩm…");
            loadProductDetail();
            loadReviews();
        });
        detailRetry.setVisibility(View.GONE);
        info.addView(detailRetry, 4);
        binding.txtSoldCount.setVisibility(View.GONE);
        binding.btnFavoriteDetail.getLayoutParams().width = dpVinmark(48);
        binding.btnFavoriteDetail.getLayoutParams().height = dpVinmark(48);
        binding.btnFavoriteDetail.setPadding(dpVinmark(12), dpVinmark(12), dpVinmark(12), dpVinmark(12));
        binding.btnFavoriteDetail.setBackground(VinmarkUi.surface(this, Color.WHITE, true));
        updateFavoriteUI(false);

        LinearLayout rating = (LinearLayout) binding.txtRatingScore.getParent();
        rating.getChildAt(1).setVisibility(View.GONE);
        binding.txtRatingScore.setTextColor(VinmarkUi.FOREST);
        binding.txtRatingScore.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        binding.txtRatingScore.setVisibility(View.GONE);
        binding.txtReviewTitle.setText("Đánh giá");
        binding.txtReviewTitle.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        ((LinearLayout.LayoutParams) binding.txtReviewTitle.getLayoutParams()).setMarginStart(0);
        binding.btnSeeAllReviews.setText("Xem tất cả");
        binding.btnSeeAllReviews.setTextColor(VinmarkUi.FOREST);
        binding.btnSeeAllReviews.setTypeface(android.graphics.Typeface.DEFAULT);
        binding.btnSeeAllReviews.setMinHeight(dpVinmark(48));
        binding.btnSeeAllReviews.setGravity(android.view.Gravity.CENTER_VERTICAL);
        binding.btnSeeAllReviews.setVisibility(View.GONE);
        android.widget.RelativeLayout.LayoutParams ratingParams =
                (android.widget.RelativeLayout.LayoutParams) rating.getLayoutParams();
        ratingParams.width = -1;
        ratingParams.addRule(android.widget.RelativeLayout.START_OF, R.id.btnSeeAllReviews);
        rating.setLayoutParams(ratingParams);
        binding.btnToggleInfo.setMinimumHeight(dpVinmark(48));
        ((TextView) binding.btnToggleInfo.getChildAt(0)).setText("Thông tin sản phẩm");
        binding.txtCategoryDetail.setText("");
        ((View) binding.txtOriginDetail.getParent()).setVisibility(View.GONE);
        ((View) binding.txtShipFromDetail.getParent()).setVisibility(View.GONE);
        ((View) binding.rvSuggestedProducts.getParent()).setVisibility(View.GONE);
    }

    private void styleVinmarkBuyBar() {
        binding.btnChat.setVisibility(View.GONE);
        binding.bottomBar.getChildAt(1).setVisibility(View.GONE);
        binding.bottomBar.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
        binding.bottomBar.setElevation(dpVinmark(4));
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.bottomBar, (view, insets) -> {
            int bottom = insets.getInsetsIgnoringVisibility(
                    androidx.core.view.WindowInsetsCompat.Type.navigationBars()
                            | androidx.core.view.WindowInsetsCompat.Type.mandatorySystemGestures()).bottom;
            view.setPadding(dpVinmark(16), dpVinmark(8), dpVinmark(16), dpVinmark(8) + bottom);
            return insets;
        });
        binding.btnAddToCart.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        binding.btnAddToCart.setMinimumHeight(dpVinmark(48));
        binding.btnAddToCart.setPadding(dpVinmark(12), dpVinmark(8), dpVinmark(12), dpVinmark(8));
        binding.btnAddToCart.setBackgroundResource(R.drawable.bg_vinmark_primary);
        binding.btnAddToCart.setContentDescription("Thêm vào giỏ");
        binding.btnAddToCart.setEnabled(false);
        binding.btnAddToCart.setAlpha(0.5f);
        binding.btnAddToCart.setOrientation(LinearLayout.HORIZONTAL);
        ImageView cart = (ImageView) binding.btnAddToCart.getChildAt(0);
        cart.setImageResource(R.drawable.ic_vinmark_cart);
        cart.setColorFilter(Color.WHITE);
        TextView addText = (TextView) binding.btnAddToCart.getChildAt(1);
        addText.setText("Thêm vào giỏ");
        addText.setTextColor(Color.WHITE);
        addText.setTextSize(16);
        addText.setTypeface(null, android.graphics.Typeface.BOLD);
        addText.setPadding(dpVinmark(8), 0, 0, 0);
        binding.btnBuyNow.setVisibility(View.GONE);
    }

    private void showVinmarkDetailError() {
        binding.txtProductName.setText("Chưa tải được sản phẩm");
        detailRetry.setVisibility(View.VISIBLE);
    }

    private void updateVinmarkReviews(int count, double rating) {
        binding.txtReviewTitle.setText(count > 0 ? "Đánh giá (" + count + ")" : "Chưa có đánh giá");
        binding.txtRatingScore.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        binding.txtRatingScore.setText(String.format(Locale.forLanguageTag("vi-VN"), "%.1f  ★  ", rating));
        binding.btnSeeAllReviews.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
    }

    private boolean isVinmarkProduct() {
        return HomeApiClient.isVinmarkProduct(productId);
    }

    private void loadSuggestedProducts() {
        Call<List<Product>> productsCall = isVinmarkProduct()
                ? HomeApiClient.getCatalogApiService().searchProducts(null, HomeApiClient.catalogAuthorization(this))
                : HomeApiClient.getApiService().getProducts();
        productsCall.enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(@NonNull Call<List<Product>> call, @NonNull Response<List<Product>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    suggestedProducts.clear();
                    List<Product> products = new ArrayList<>(response.body());
                    if (isVinmarkProduct() && currentProduct.getCategory() != null) {
                        String category = currentProduct.getCategory();
                        products.sort(java.util.Comparator.comparing(p -> !category.equals(p.getCategory())));
                    }
                    for (Product p : products) {
                        // Filter out current product and hidden products
                        String pId = p.get_id() != null ? p.get_id() : p.getId();
                        if (pId != null && !pId.equals(productId)
                                && (!isVinmarkProduct() || p.getStock() > 0)
                                && (p.getStatus() == null || "active".equalsIgnoreCase(p.getStatus()))) {
                            suggestedProducts.add(p);
                        }
                        if (suggestedProducts.size() >= 6) break; // Limit suggestions
                    }
                    if (vinmarkSuggestedAdapter != null) {
                        vinmarkSuggestedAdapter.notifyDataSetChanged();
                        ((View) binding.rvSuggestedProducts.getParent()).setVisibility(
                                suggestedProducts.isEmpty() ? View.GONE : View.VISIBLE);
                    } else {
                        suggestedAdapter.setData(suggestedProducts);
                    }
                }
            }

            @Override
            public void onFailure(@NonNull Call<List<Product>> call, @NonNull Throwable t) {
                // Silently fail
            }
        });
    }

    private void loadProductDetail() {
        Call<Product> detailCall = isVinmarkProduct()
                ? HomeApiClient.getCatalogApiService().getProductDetail(productId)
                : HomeApiClient.getApiService().getProductDetail(productId);
        detailCall.enqueue(new Callback<Product>() {
            @Override
            public void onResponse(Call<Product> call, Response<Product> response) {
                if (isFinishing() || isDestroyed()) return;
                if (response.isSuccessful() && response.body() != null) {
                    Product product = response.body();
                    // Check if product is hidden/inactive
                    if (product.getStatus() != null && !product.getStatus().equalsIgnoreCase("active")) {
                        Toast.makeText(ProductDetailActivity.this, "Sản phẩm hiện không còn kinh doanh hoặc đã bị ẩn", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }
                    displayProduct(product);
                } else if (isVinmarkProduct()) {
                    showVinmarkDetailError();
                } else {
                    Toast.makeText(ProductDetailActivity.this, "Lỗi tải chi tiết sản phẩm", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Product> call, Throwable t) {
                if (isFinishing() || isDestroyed()) return;
                if (isVinmarkProduct()) showVinmarkDetailError();
                else Toast.makeText(ProductDetailActivity.this, "Lỗi kết nối", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void displayProduct(Product product) {
        boolean firstLoad = currentProduct == null;
        this.currentProduct = product;
        if (firstLoad && isVinmarkProduct()) loadSuggestedProducts();
        // Basic Info
        binding.txtProductName.setText(product.getName());

        // Price Logic
        Double dPrice = product.getDiscountPrice();
        if (!isVinmarkProduct() && dPrice != null && dPrice > 0) {
            binding.txtPrice.setText(formatPrice(dPrice));
            binding.txtOriginalPrice.setText(formatPrice(product.getPrice()));
            binding.txtOriginalPrice.setVisibility(View.VISIBLE);
            binding.txtOriginalPrice.setPaintFlags(binding.txtOriginalPrice.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        } else {
            binding.txtPrice.setText(formatPrice(product.getPrice()));
            binding.txtOriginalPrice.setVisibility(View.GONE);
        }

        if (isVinmarkProduct()) {
            binding.txtPrice.setText(com.project.muse_android.cart.VinmarkQuantitySheet.money(product.getSaleUnitPrice())
                    + com.project.muse_android.cart.VinmarkQuantitySheet.unitSuffix(product));
            if (product.hasSale()) {
                binding.txtOriginalPrice.setText(com.project.muse_android.cart.VinmarkQuantitySheet.money(product.getPrice()));
                binding.txtOriginalPrice.setVisibility(View.VISIBLE);
            }
            String offer = product.getOfferDescription();
            if (product.hasSale()) {
                offer = "Giảm " + product.getSalePercent() + "%"
                        + (android.text.TextUtils.isEmpty(offer) ? "" : " · " + offer);
            }
            productOffer.setText(offer);
            productOffer.setVisibility(android.text.TextUtils.isEmpty(offer) ? View.GONE : View.VISIBLE);
            binding.btnAddToCart.setEnabled(product.getStock() > 0);
            binding.btnAddToCart.setAlpha(product.getStock() > 0 ? 1f : 0.5f);
            boolean available = product.getStock() > 0;
            ((TextView) binding.btnAddToCart.getChildAt(1)).setText(available ? "Thêm vào giỏ" : "Hết hàng");
            binding.btnAddToCart.setContentDescription(available ? "Thêm vào giỏ" : "Hết hàng");
            stockBadge.setVisibility(View.VISIBLE);
            stockBadge.setText(available ? "Còn hàng" : "Hết hàng");
            stockBadge.setTextColor(available ? VinmarkUi.FOREST : VinmarkUi.ERROR);
            stockBadge.setBackground(VinmarkUi.shape(this,
                    available ? VinmarkUi.LEAF : 0xffffefec, 12, false));
            binding.txtMaterialLabel.setText(R.string.catalog_unit);
            binding.txtOriginDetail.setText("-");
            binding.txtShipFromDetail.setText("-");
        }

        // Stats
        binding.txtSoldCount.setText(String.format(Locale.getDefault(), "Đã bán %d", product.getSoldCount()));
        binding.txtRatingScore.setText(String.valueOf(product.getRating()));

        binding.txtReviewTitle.setText(String.format(Locale.getDefault(), "Đánh giá sản phẩm (%d)", product.getReviewCount()));
        if (isVinmarkProduct()) updateVinmarkReviews(
                loadedReviewCount == null ? product.getReviewCount() : loadedReviewCount, product.getRating());

        // Stock and Category
        binding.txtStockDetail.setText(product.getStock() > 0 ? String.format(Locale.getDefault(), "Còn hàng (%d)", product.getStock()) : "Hết hàng");
        String detail = isVinmarkProduct() ? product.getUnit() : product.getMaterial();
        binding.txtMaterialDetail.setText(detail == null || detail.isEmpty() ? "-" : detail);

        // Static info as requested
        binding.txtOriginDetail.setText("Việt Nam");
        binding.txtShipFromDetail.setText("Thành phố Hồ Chí Minh");

        if (product.getStock() <= 0) {
            if (!isVinmarkProduct()) {
                binding.txtSoldOut.setVisibility(View.VISIBLE);
                binding.btnBuyNow.setEnabled(false);
                binding.btnBuyNow.setAlpha(0.5f);
            }
        }

        // Load Category Name for Breadcrumb
        loadCategoryName(product.getCategory());

        // Description
        if (product.getDescription() != null && !product.getDescription().isEmpty()) {
            CharSequence parsedHtml = HtmlCompat.fromHtml(product.getDescription(), HtmlCompat.FROM_HTML_MODE_LEGACY);
            binding.txtDescription.setText(trimTrailingWhitespace(parsedHtml));
        } else {
            binding.txtDescription.setText("Mô tả đang được cập nhật...");
        }

        // Image
        if (product.getImages() != null && !product.getImages().isEmpty()) {
            ImageAdapter adapter = new ImageAdapter(product.getImages());
            if (isVinmarkProduct()) binding.viewPagerImages.setBackgroundColor(Color.WHITE);
            binding.viewPagerImages.setAdapter(adapter);

            binding.txtImageIndicator.setVisibility(product.getImages().size() > 1 ? View.VISIBLE : View.GONE);
            binding.txtImageIndicator.setText(String.format(Locale.getDefault(), "1/%d", product.getImages().size()));

            binding.viewPagerImages.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
                @Override
                public void onPageSelected(int position) {
                    super.onPageSelected(position);
                    binding.txtImageIndicator.setText(String.format(Locale.getDefault(), "%d/%d", position + 1, product.getImages().size()));
                }
            });
        }

        // Colors & Sizes
        setupColors(product.getColors());
        
        // Cung cấp cả product để lấy được đầy đủ danh sách size (từ cả variants và sizes)
        setupSizes(product);

        // Check if product is in wishlist
        String pId = product.get_id() != null ? product.get_id() : product.getId();
        WishlistManager.getInstance(this).isInWishlist(pId, new WishlistManager.WishlistCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean inWishlist) {
                product.setFavorite(inWishlist);
                updateFavoriteUI(inWishlist);
            }

            @Override
            public void onError(String message) {
                product.setFavorite(false);
                updateFavoriteUI(false);
            }
        });

        binding.btnFavoriteDetail.setOnClickListener(v -> {
            toggleFavorite(product);
        });
    }

    private void performFavoriteApiCall(Product product, int position) {
        String pId = product.get_id() != null ? product.get_id() : product.getId();
        if (product.isFavorite()) {
            WishlistManager.getInstance(this).addToWishlist(pId, new WishlistManager.WishlistCallback<WishlistResponse>() {
                @Override
                public void onSuccess(WishlistResponse result) {
                    Toast.makeText(ProductDetailActivity.this, "Đã thêm vào yêu thích", Toast.LENGTH_SHORT).show();
                }
                @Override
                public void onError(String message) {
                    product.setFavorite(false);
                    if (position != -1 && vinmarkSuggestedAdapter != null) vinmarkSuggestedAdapter.notifyItemChanged(position);
                    else if (position != -1) suggestedAdapter.notifyItemChanged(position);
                    else updateFavoriteUI(false);
                    Toast.makeText(ProductDetailActivity.this, "Lỗi: " + message, Toast.LENGTH_SHORT).show();
                }
            });
        } else {
            WishlistManager.getInstance(this).removeFromWishlist(pId, new WishlistManager.WishlistCallback<WishlistResponse>() {
                @Override
                public void onSuccess(WishlistResponse result) {
                    Toast.makeText(ProductDetailActivity.this, "Đã xóa khỏi danh sách yêu thích", Toast.LENGTH_SHORT).show();
                }
                @Override
                public void onError(String message) {
                    product.setFavorite(true);
                    if (position != -1 && vinmarkSuggestedAdapter != null) vinmarkSuggestedAdapter.notifyItemChanged(position);
                    else if (position != -1) suggestedAdapter.notifyItemChanged(position);
                    else updateFavoriteUI(true);
                    Toast.makeText(ProductDetailActivity.this, "Lỗi: " + message, Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void updateFavoriteUI(boolean isFavorite) {
        if (isVinmarkProduct()) {
            binding.btnFavoriteDetail.setImageTintList(null);
            binding.btnFavoriteDetail.setImageResource(isFavorite ? R.drawable.ic_vinmark_heart_filled : R.drawable.ic_vinmark_heart);
            binding.btnFavoriteDetail.setSelected(isFavorite);
            return;
        }
        if (isFavorite) {
            binding.btnFavoriteDetail.setImageResource(R.drawable.ic_favorite_filled);
            binding.btnFavoriteDetail.setImageTintList(null);
        } else {
            binding.btnFavoriteDetail.setImageResource(R.drawable.ic_favorite);
            binding.btnFavoriteDetail.setImageTintList(ColorStateList.valueOf(Color.parseColor("#333333")));
        }
    }

    private void toggleFavorite(Product product) {
        if (product == null) return;

        com.project.utils.SessionManager sessionManager = new com.project.utils.SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            Toast.makeText(this, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show();
            return;
        }

        // Manual toggle
        product.setFavorite(!product.isFavorite());
        updateFavoriteUI(product.isFavorite());
        
        performFavoriteApiCall(product, -1);
    }

    private void loadCategoryName(String categoryId) {
        if (categoryId == null) return;
        HomeApiService homeService = HomeApiClient.getHomeApiService();
        Call<List<Category>> categoriesCall = isVinmarkProduct()
                ? HomeApiClient.getCatalogApiService().getCategories()
                : homeService.getCategories();
        categoriesCall.enqueue(new Callback<List<Category>>() {
            @Override
            public void onResponse(Call<List<Category>> call, Response<List<Category>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    for (Category cat : response.body()) {
                        if (cat.getId().equals(categoryId)) {
                            binding.txtCategoryDetail.setText(cat.getName());
                            break;
                        }
                    }
                }
            }
            @Override
            public void onFailure(Call<List<Category>> call, Throwable t) {}
        });
    }

    private void setupColors(List<String> colors) {
        binding.layoutColorsDetail.removeAllViews();
        if (colors == null || colors.isEmpty()) {
            binding.txtSelectedColorLabel.setVisibility(View.GONE);
            return;
        }

        binding.txtSelectedColorLabel.setVisibility(View.VISIBLE);
        float density = getResources().getDisplayMetrics().density;
        int dotSize = (int) (32 * density);
        int margin = (int) (12 * density);

        final View[] selectedDot = {null};

        for (int i = 0; i < colors.size(); i++) {
            String colorStr = colors.get(i);
            View dot = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dotSize, dotSize);
            params.setMargins(0, 0, margin, 0);
            dot.setLayoutParams(params);

            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.OVAL);
            try {
                shape.setColor(Color.parseColor(colorStr.startsWith("#") ? colorStr : mapColorNameToHex(colorStr)));
            } catch (Exception e) {
                shape.setColor(Color.LTGRAY);
            }

            // Default stroke
            shape.setStroke((int) (2 * density), Color.parseColor("#DDDDDD"));
            dot.setBackground(shape);

            dot.setOnClickListener(v -> {
                // Reset previous selection
                if (selectedDot[0] != null) {
                    ((GradientDrawable) selectedDot[0].getBackground()).setStroke((int) (2 * density), Color.parseColor("#DDDDDD"));
                }

                // Set new selection
                shape.setStroke((int) (3 * density), Color.BLACK);
                selectedDot[0] = dot;
                selectedColor = colorStr;
                binding.txtSelectedColorLabel.setText(String.format("Màu sắc: %s", colorStr));
            });

            binding.layoutColorsDetail.addView(dot);

            // Select first color by default
            if (i == 0) {
                dot.performClick();
            }
        }
    }

    private String mapColorNameToHex(String name) {
        if (name == null) return "#E0E0E0";
        String colorName = name.toLowerCase().trim();

        // Basic Colors
        if (colorName.contains("trắng") || colorName.contains("white")) return "#FFFFFF";
        if (colorName.contains("đen") || colorName.contains("black")) return "#000000";
        if (colorName.contains("xám") || colorName.contains("gray") || colorName.contains("grey") || colorName.contains("ghi")) return "#808080";
        
        // Metallics
        if (colorName.contains("bạc") || colorName.contains("silver")) return "#C0C0C0";
        if (colorName.contains("vàng đồng") || colorName.contains("gold")) return "#D4AF37";
        
        // Blues
        if (colorName.contains("navy") || colorName.contains("xanh than") || colorName.contains("than")) return "#000080";
        if (colorName.contains("sky") || colorName.contains("da trời")) return "#87CEEB";
        if (colorName.contains("xanh dương") || colorName.contains("blue") || colorName.equals("xanh")) return "#0000FF";
        if (colorName.contains("cobalt") || colorName.contains("xanh coban")) return "#0047AB";
        
        // Reds & Pinks
        if (colorName.contains("đỏ đô") || colorName.contains("burgundy") || colorName.contains("đỏ rượu")) return "#800000";
        if (colorName.contains("đỏ") || colorName.contains("red")) return "#FF0000";
        if (colorName.contains("hồng phấn") || colorName.contains("rose")) return "#FF66CC";
        if (colorName.contains("hồng") || colorName.contains("pink")) return "#FFC0CB";
        if (colorName.contains("fuchsia") || colorName.contains("hồng sen")) return "#FF00FF";
        
        // Purples
        if (colorName.contains("tím") || colorName.contains("purple") || colorName.contains("violet")) return "#800080";
        if (colorName.contains("mận") || colorName.contains("plum")) return "#8E4585";
        if (colorName.contains("lavender") || colorName.contains("oải hương")) return "#E6E6FA";
        
        // Greens
        if (colorName.contains("rêu") || colorName.contains("olive")) return "#808000";
        if (colorName.contains("xanh lá") || colorName.contains("green")) return "#008000";
        if (colorName.contains("cốm") || colorName.contains("mint")) return "#98FF98";
        if (colorName.contains("xanh ngọc") || colorName.contains("teal") || colorName.contains("turquoise")) return "#008080";
        
        // Browns & Earth Tones
        if (colorName.contains("nâu") || colorName.contains("brown") || colorName.contains("bò")) return "#A52A2A";
        if (colorName.contains("be") || colorName.contains("beige") || colorName.contains("kem") || colorName.contains("cream")) return "#F5F5DC";
        if (colorName.contains("khaki") || colorName.contains("cát")) return "#C3B091";
        if (colorName.contains("nâu đất") || colorName.contains("terracotta")) return "#E2725B";
        
        // Oranges & Yellows
        if (colorName.contains("cam") || colorName.contains("orange")) return "#FFA500";
        if (colorName.contains("gạch") || colorName.contains("brick")) return "#B22222";
        if (colorName.contains("vàng") || colorName.contains("yellow")) return "#FFFF00";
        if (colorName.contains("mù tạt") || colorName.contains("mustard")) return "#FFDB58";
        
        // Patterns & Multi
        if (colorName.contains("đa sắc") || colorName.contains("nhiều màu") || colorName.contains("multi")) return "#CCCCCC";
        if (colorName.contains("họa tiết") || colorName.contains("hoa") || colorName.contains("caro")) return "#F0F0F0";

        return "#E0E0E0";
    }

    private void setupSizes(Product product) {
        binding.chipGroupSizes.removeAllViews();
        
        java.util.List<String> sizeNames = new java.util.ArrayList<>();
        
        // 1. Lấy từ variants (nguồn chính xác về tồn kho)
        if (product.getVariants() != null) {
            for (com.project.models.ProductVariant v : product.getVariants()) {
                if (v.getSize() != null && !sizeNames.contains(v.getSize())) {
                    sizeNames.add(v.getSize());
                }
            }
        }
        
        // 2. Lấy bổ sung từ sizes (để hiện các size đã hết hàng hoàn toàn, không có trong variants)
        if (product.getSizes() != null) {
            for (Product.ProductSize ps : product.getSizes()) {
                if (ps.getSize() != null && !sizeNames.contains(ps.getSize())) {
                    sizeNames.add(ps.getSize());
                }
            }
        }

        if (sizeNames.isEmpty()) {
            binding.txtSelectedSizeLabel.setVisibility(View.GONE);
            return;
        }

        // Sắp xếp kích cỡ để hiển thị đúng thứ tự (ví dụ: 36, 37, 38 hoặc S, M, L)
        try {
            sizeNames.sort((s1, s2) -> {
                try {
                    Double d1 = Double.parseDouble(s1.replaceAll("[^0-9.]", ""));
                    Double d2 = Double.parseDouble(s2.replaceAll("[^0-9.]", ""));
                    return d1.compareTo(d2);
                } catch (Exception e) {
                    // Logic sắp xếp cho S, M, L, XL
                    String order = "XXS XS S M L XL XXL 2XL 3XL";
                    int i1 = order.indexOf(s1.toUpperCase());
                    int i2 = order.indexOf(s2.toUpperCase());
                    if (i1 != -1 && i2 != -1) return Integer.compare(i1, i2);
                    return s1.compareTo(s2);
                }
            });
        } catch (Exception ignored) {}

        binding.txtSelectedSizeLabel.setVisibility(View.VISIBLE);
        binding.txtSelectedSizeLabel.setText("Kích cỡ");

        int firstAvailableId = -1;

        for (String sizeName : sizeNames) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_variant, binding.chipGroupSizes, false);
            chip.setText(sizeName);
            
            int chipId = View.generateViewId();
            chip.setId(chipId);

            chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    selectedSize = sizeName;
                    binding.txtSelectedSizeLabel.setText(String.format("Kích cỡ: %s", sizeName));
                }
            });

            // Kiểm tra xem size này có còn hàng không (trong bất kỳ variant nào)
            boolean hasStock = false;
            if (product.getVariants() != null) {
                for (com.project.models.ProductVariant v : product.getVariants()) {
                    if (sizeName.equals(v.getSize()) && v.getQuantity() > 0) {
                        hasStock = true;
                        break;
                    }
                }
            }

            if (!hasStock) {
                chip.setEnabled(false);
                chip.setAlpha(0.3f);
                chip.setCheckable(false); // Không cho phép chọn nếu hết hàng
            } else {
                if (firstAvailableId == -1) {
                    firstAvailableId = chipId;
                }
            }

            binding.chipGroupSizes.addView(chip);
        }

        // Auto-select first available size
        if (firstAvailableId != -1) {
            final int idToCheck = firstAvailableId;
            binding.chipGroupSizes.post(() -> {
                binding.chipGroupSizes.check(idToCheck);
            });
        }
    }

    private void setupCollapsibleSections() {
        if (isVinmarkProduct()) {
            binding.layoutInfoContent.setVisibility(View.VISIBLE);
            binding.imgInfoArrow.setRotation(90);
        }
        binding.btnToggleSizeGuide.setOnClickListener(v -> {
            boolean isVisible = binding.imgSizeGuideContent.getVisibility() == View.VISIBLE;
            binding.imgSizeGuideContent.setVisibility(isVisible ? View.GONE : View.VISIBLE);
            binding.imgSizeGuideArrow.setRotation(isVisible ? 0 : 90);
        });

        binding.btnToggleInfo.setOnClickListener(v -> {
            boolean isVisible = binding.layoutInfoContent.getVisibility() == View.VISIBLE;
            binding.layoutInfoContent.setVisibility(isVisible ? View.GONE : View.VISIBLE);
            binding.imgInfoArrow.setRotation(isVisible ? 0 : 90);
        });
    }

    private String formatPrice(double price) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(new Locale("vi", "VN"));
        symbols.setGroupingSeparator('.');
        DecimalFormat decimalFormat = new DecimalFormat("#,###", symbols);
        return decimalFormat.format(price) + " VNĐ";
    }

    private void setupActionButtons() {
        binding.btnAddToCart.setOnClickListener(v -> {
            if (currentProduct == null) return;
            if (isVinmarkProduct()) {
                if (currentProduct.getStock() > 0) com.project.muse_android.cart.VinmarkQuantitySheet.show(this, currentProduct, this::refreshCartBadge);
                return;
            }

            if (!selectedColor.isEmpty() && !selectedSize.isEmpty()) {
                // Add directly if already selected
                CartManager.getInstance(this).addToCart(currentProduct, selectedColor, selectedSize, 1, new CartManager.CartCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(ProductDetailActivity.this, "Đã thêm vào giỏ hàng", Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        Toast.makeText(ProductDetailActivity.this, "Lỗi: " + message, Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                // Otherwise show bottom sheet
                ProductVariantBottomSheetFragment variantSheet = new ProductVariantBottomSheetFragment(currentProduct, selectedColor, selectedSize, 1);
                variantSheet.setButtonText("Thêm vào giỏ hàng");
                variantSheet.setOnVariantSelectedListener((color, size, quantity) -> {
                    CartManager.getInstance(this).addToCart(currentProduct, color, size, quantity, new CartManager.CartCallback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            Toast.makeText(ProductDetailActivity.this, "Đã thêm vào giỏ hàng", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(ProductDetailActivity.this, "Lỗi: " + message, Toast.LENGTH_SHORT).show();
                        }
                    });
                });
                variantSheet.show(getSupportFragmentManager(), "ProductVariantBottomSheet");
            }
        });

        binding.btnBuyNow.setOnClickListener(v -> {
            if (isVinmarkProduct()) {
                openVinmarkCartTab();
                return;
            }
            com.project.utils.SessionManager sessionManager = new com.project.utils.SessionManager(this);
            if (!sessionManager.isLoggedIn()) {
                Toast.makeText(this, "Vui lòng đăng nhập hoặc đăng ký để tiếp tục mua hàng", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(this, com.project.muse_android.auth.AuthActivity.class);
                intent.putExtra("from_checkout", true);
                startActivity(intent);
                return;
            }

            if (currentProduct == null) return;

            if (!selectedColor.isEmpty() && !selectedSize.isEmpty()) {
                navigateToCheckout(currentProduct, selectedColor, selectedSize, 1);
            } else {
                ProductVariantBottomSheetFragment variantSheet = new ProductVariantBottomSheetFragment(currentProduct, selectedColor, selectedSize, 1);
                variantSheet.setButtonText("Mua ngay");
                variantSheet.setOnVariantSelectedListener((color, size, quantity) -> {
                    navigateToCheckout(currentProduct, color, size, quantity);
                });
                variantSheet.show(getSupportFragmentManager(), "ProductVariantBottomSheet");
            }
        });

        binding.btnFavoriteDetail.setOnClickListener(v -> {
            if (currentProduct == null) return;
            toggleFavorite(currentProduct);
        });

        binding.btnSeeAllReviews.setOnClickListener(v -> {
            Intent intent = new Intent(this, HomeApiClient.isVinmarkProduct(productId)
                    ? VinmarkProductReviewsActivity.class : ProductReviewsActivity.class);
            intent.putExtra("product_id", productId);
            if (currentProduct != null) {
                intent.putExtra("product_name", currentProduct.getName());
                intent.putExtra("avg_rating", currentProduct.getRating());
                intent.putExtra("total_reviews", currentProduct.getReviewCount());
            }
            startActivity(intent);
        });

        binding.btnChat.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.project.muse_android.profile.ShopChatActivity.class);
            startActivity(intent);
        });
    }

    private void loadReviews() {
        Call<ReviewResponse> reviews = isVinmarkProduct()
                ? HomeApiClient.getCatalogApiService().getProductReviews(productId)
                : HomeApiClient.getApiService().getProductReviews(productId);
        reviews.enqueue(new Callback<ReviewResponse>() {
            @Override
            public void onResponse(Call<ReviewResponse> call, Response<ReviewResponse> response) {
                if (isFinishing() || isDestroyed()) return;
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    List<com.project.models.ProductReview> allReviews = response.body().getData();

                    // Cập nhật lại số lượng đánh giá thực tế từ API để đồng bộ
                    int actualCount = response.body().getTotal();
                    loadedReviewCount = actualCount;
                    binding.txtReviewTitle.setText(String.format(Locale.getDefault(), "Đánh giá sản phẩm (%d)", actualCount));

                    if (!allReviews.isEmpty()) {
                        double sum = 0;
                        for (com.project.models.ProductReview r : allReviews) sum += r.getRating();
                        double actualAvg = sum / allReviews.size();
                        binding.txtRatingScore.setText(String.format(Locale.getDefault(), "%.1f", actualAvg));
                        if (isVinmarkProduct()) updateVinmarkReviews(actualCount,
                                currentProduct == null ? actualAvg : currentProduct.getRating());

                        // Display only 1 review in detail screen
                        List<com.project.models.ProductReview> singleReviewList = new ArrayList<>();
                        singleReviewList.add(allReviews.get(0));

                        ProductReviewAdapter adapter = new ProductReviewAdapter(singleReviewList);
                        adapter.setOnImageClickListener((images, imgPos, review) -> {
                            Intent intent = new Intent(ProductDetailActivity.this, FullScreenReviewImageActivity.class);
                            intent.putStringArrayListExtra("images", new ArrayList<>(images));
                            intent.putExtra("position", imgPos);
                            intent.putExtra("product_id", productId);
                            
                            intent.putExtra("user_name", review.getCustomerName());
                            intent.putExtra("user_avatar", review.getUserAvatar());
                            intent.putExtra("rating", review.getRating());
                            intent.putExtra("comment", review.getContent());
                            intent.putExtra("date", review.getCreatedAt());
                            intent.putExtra("helpful_count", review.getHelpfulCount());
                            
                            String variant = review.getVariantInfo();
                            if (variant == null || variant.isEmpty() || variant.equals("-")) {
                                String color = review.getColor();
                                String size = review.getSize();
                                if (color != null && size != null) variant = color + ", " + size;
                                else if (color != null) variant = color;
                                else if (size != null) variant = size;
                            }
                            intent.putExtra("variant", variant);

                            startActivity(intent);
                        });

                        binding.rvSingleReview.setLayoutManager(new LinearLayoutManager(ProductDetailActivity.this));
                        binding.rvSingleReview.setAdapter(adapter);
                        binding.rvSingleReview.setVisibility(View.VISIBLE);
                    } else {
                        binding.rvSingleReview.setVisibility(View.GONE);
                        if (isVinmarkProduct()) updateVinmarkReviews(actualCount,
                                currentProduct == null ? 0 : currentProduct.getRating());
                    }
                }
            }

            @Override
            public void onFailure(Call<ReviewResponse> call, Throwable t) {
                // Silently fail for detail screen
            }
        });
    }
    private void navigateToCheckout(Product product, String color, String size, int quantity) {
        // Create a copy of the product for checkout
        Product checkoutProduct = new Product();
        checkoutProduct.setId(product.getId());
        checkoutProduct.setName(product.getName());
        checkoutProduct.setPrice(product.getPrice());
        checkoutProduct.setDiscountPrice(product.getDiscountPrice());
        checkoutProduct.setImages(product.getImages());
        checkoutProduct.setQuantity(quantity);

        // Set only the selected variant for correct display in Checkout adapter
        ProductVariant selectedVariant = new ProductVariant();
        selectedVariant.setColor(color);
        selectedVariant.setSize(size);
        List<ProductVariant> variants = new ArrayList<>();
        variants.add(selectedVariant);
        checkoutProduct.setVariants(variants);

        ArrayList<Product> productList = new ArrayList<>();
        productList.add(checkoutProduct);

        Intent intent = new Intent(this, CheckoutActivity.class);
        intent.putParcelableArrayListExtra("products", productList);
        startActivity(intent);
    }

    // Adapter for ViewPager2
    private class ImageAdapter extends RecyclerView.Adapter<ImageAdapter.ImageViewHolder> {
        private List<Product.ProductImage> images;

        public ImageAdapter(List<Product.ProductImage> images) {
            this.images = images;
        }

        @NonNull
        @Override
        public ImageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ImageView imageView = new ImageView(parent.getContext());
            imageView.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            imageView.setScaleType(isVinmarkProduct() ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            if (isVinmarkProduct()) imageView.setPadding(dpVinmark(12), dpVinmark(8), dpVinmark(12), dpVinmark(8));
            return new ImageViewHolder(imageView);
        }

        @Override
        public void onBindViewHolder(@NonNull ImageViewHolder holder, int position) {
            String imageUrl = images.get(position).getUrl();
            if (imageUrl != null && !imageUrl.startsWith("http")) {
                imageUrl = BASE_URL + (imageUrl.startsWith("/") ? "" : "/") + imageUrl;
            }
            Glide.with(holder.itemView.getContext())
                    .load(imageUrl)
                    .placeholder(isVinmarkProduct() ? R.drawable.ic_vinmark_image : R.drawable.image)
                    .error(isVinmarkProduct() ? R.drawable.ic_vinmark_image : R.drawable.image)
                    .into(holder.imageView);

            final String finalUrl = imageUrl;
            holder.itemView.setOnClickListener(v -> {
                Intent intent = new Intent(ProductDetailActivity.this, FullScreenReviewImageActivity.class);
                java.util.ArrayList<String> imageUrls = new java.util.ArrayList<>();
                for (Product.ProductImage image : images) {
                    imageUrls.add(image.getUrl());
                }
                intent.putStringArrayListExtra("images", imageUrls);
                intent.putExtra("position", position);
                intent.putExtra("product_id", productId);
                intent.putExtra("is_review", false);
                startActivity(intent);
            });
        }

        @Override
        public int getItemCount() {
            return images != null ? images.size() : 0;
        }

        class ImageViewHolder extends RecyclerView.ViewHolder {
            ImageView imageView;
            public ImageViewHolder(@NonNull ImageView itemView) {
                super(itemView);
                this.imageView = itemView;
            }
        }
    }

    private CharSequence trimTrailingWhitespace(CharSequence source) {
        if (source == null) return "";
        int i = source.length() - 1;
        while (i >= 0 && Character.isWhitespace(source.charAt(i))) {
            i--;
        }
        return source.subSequence(0, i + 1);
    }
}


