package com.project.muse_android.home;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.GridLayoutManager;

import com.project.adapters.BannerAdapter;
import com.project.adapters.CategoryAdapter;
import com.project.adapters.ProductAdapter;
import com.project.models.Banner;
import com.project.models.Category;
import com.project.models.Product;
import com.project.muse_android.R;
import com.project.muse_android.databinding.FragmentHomeBinding;
import com.project.muse_android.product.ProductDetailActivity;
import com.project.muse_android.search.SearchActivity;
import com.project.network.HomeApiClient;
import com.project.network.HomeApiService;
import com.project.network.VinmarkRead;
import com.project.utils.SessionManager;
import com.project.utils.ViewUtils;
import com.project.utils.WishlistManager;
import com.project.models.WishlistResponse;
import com.project.muse_android.dialog.NewMemberOfferBottomSheet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeFragment extends Fragment {

    private static boolean isOfferDialogShownInSession = false;

    private FragmentHomeBinding binding;
    private CategoryAdapter categoryAdapter;
    private BannerAdapter bannerAdapter;
    private ProductAdapter productAdapter;

    private final List<Category> categoryList = new ArrayList<>();
    private final List<Banner> bannerList = new ArrayList<>();
    private final List<Product> allProducts = new ArrayList<>();
    private final List<Product> hotProducts = new ArrayList<>();
    private final List<Product> newProducts = new ArrayList<>();
    private final List<Product> displayProducts = new ArrayList<>();

    private HomeApiService homeApiService;
    private VinmarkRead<List<Product>> productRead;
    private VinmarkRead<List<Category>> categoryRead;
    private Call<List<Product>> wishlistRead;
    private final Set<String> editedFavorites = new HashSet<>();

    private final Handler slideHandler = new Handler(Looper.getMainLooper());
    private Call<List<Banner>> bannerRead;
    private final Runnable sliderRunnable = () -> {
        if (binding == null || !isResumed() || bannerList.size() < 2) return;
        int next = (binding.vpBanners.getCurrentItem() + 1) % bannerList.size();
        binding.vpBanners.setCurrentItem(next, true);
    };
    private int selectedTab = 0; // 0: Hot, 1: New

    private final List<Category> allCategories = new ArrayList<>();

    private static final int HOME_CATEGORY_COLUMNS = 4;
    private static final int HOME_CATEGORY_LIMIT = HOME_CATEGORY_COLUMNS * 2;
    private static final int HOME_PRODUCT_LIMIT = 6;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Khởi tạo các API Service từ HomeApiClient để đảm bảo cấu hình GSON đúng
        homeApiService = HomeApiClient.getHomeApiService();

        setupRecyclerViews();
        setupViewPager();
        setupClickEffects();

        setupTabInteraction();
        if (getResources().getConfiguration().fontScale >= 1.3f) {
            binding.layoutTabs.setOrientation(LinearLayout.VERTICAL);
            binding.layoutTabs.setGravity(android.view.Gravity.START);
        }



        // Sử dụng Helper để tự động đẩy Header xuống dưới Status Bar
        ViewUtils.applySystemBarsPadding(binding.header, true, false);
        binding.nestedScrollView.setOnScrollChangeListener(
                (androidx.core.widget.NestedScrollView.OnScrollChangeListener)
                        (scroll, x, y, oldX, oldY) -> updateStatusBar());

        androidx.core.view.ViewCompat.setAccessibilityHeading(binding.txtCategoryTitle, true);
        View.OnClickListener toAllProducts = v -> {
            Intent intent = new Intent(getActivity(), com.project.muse_android.product.CategoryProductsActivity.class);
            intent.putExtra("category_id", "all");
            startActivity(intent);
        };

        binding.btnAllProducts.setOnClickListener(toAllProducts);
        binding.btnMenu.setOnClickListener(v -> {
            if (HomeApiClient.usesVinmarkCatalog()) {
                ((com.project.muse_android.main.MainActivity) requireActivity()).openCategoryMenu();
            } else {
                Navigation.findNavController(v).navigate(R.id.navigation_explore);
            }
        });
        binding.deliveryLocation.setOnClickListener(v -> startActivity(new Intent(requireContext(), com.project.muse_android.address.VinmarkAddressesActivity.class)));
        binding.btnRetry.setOnClickListener(v -> loadProducts());
        binding.btnViewAllCategories.setOnClickListener(v -> binding.btnMenu.performClick());

        setInitialStates();

        if (!HomeApiClient.usesVinmarkCatalog()) {
            new Handler(Looper.getMainLooper()).postDelayed(this::checkAndShowNewMemberOffer, 2000);
        }
        loadCategories();


    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            updateStatusBar();
            if (categoryRead == null && allCategories.isEmpty()) loadCategories();
            loadProducts();
            loadDeliveryAddress();
            loadBanners();
            scheduleBannerSlide();
        }
    }

    @Override public void onPause() {
        slideHandler.removeCallbacks(sliderRunnable);
        super.onPause();
    }

    private void setInitialStates() {
        if (binding == null) return;
        // Đặt alpha là 1 để không bị mờ lúc bắt đầu
        binding.header.setAlpha(1f);
        binding.searchBar.setAlpha(1f);

        if (binding.rvCategories != null && binding.rvCategories.getParent() instanceof LinearLayout) {
            LinearLayout contentLayout = (LinearLayout) binding.rvCategories.getParent();
            for (int i = 0; i < contentLayout.getChildCount(); i++) {
                contentLayout.getChildAt(i).setAlpha(1f);
            }
        } else {
            binding.rvProducts.setAlpha(1f);
        }
    }

    private void setupRecyclerViews() {
        // Category RV
        binding.rvCategories.setLayoutManager(new GridLayoutManager(requireContext(), HOME_CATEGORY_COLUMNS));
        binding.rvCategories.setFocusable(false);
        categoryAdapter = new CategoryAdapter(categoryList, category -> {
            // Chuyển sang CategoryProductsActivity cho tất cả danh mục (bao gồm cả "Tất cả")
            Intent intent = new Intent(getActivity(), com.project.muse_android.product.CategoryProductsActivity.class);
            intent.putExtra("category_id", category.getId());
            startActivity(intent);
        });

        // DISABLE selection highlight for Home screen
        categoryAdapter.setSelectionEnabled(false);
        categoryAdapter.setHomeStyle(true);
        categoryAdapter.setGridCells(true);

        binding.rvCategories.setAdapter(categoryAdapter);

        // Product RV
        boolean vinmark = HomeApiClient.usesVinmarkCatalog();
        binding.rvProducts.setLayoutManager(vinmark
                ? new GridLayoutManager(requireContext(), com.project.muse_android.ui.VinmarkUi.catalogColumns(requireContext()))
                : new androidx.recyclerview.widget.LinearLayoutManager(requireContext(),
                        androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false));
        productAdapter = new ProductAdapter(displayProducts, HomeApiClient.usesVinmarkCatalog()
                ? ProductAdapter.TYPE_VINMARK_HOME : ProductAdapter.TYPE_HOME, product -> {
            Intent intent = new Intent(getContext(), ProductDetailActivity.class);
            intent.putExtra("product_id", product.get_id());
            startActivity(intent);
        });
        productAdapter.setOnFavoriteClickListener(product -> {
            SessionManager sessionManager = new SessionManager(requireContext());
            if (HomeApiClient.usesVinmarkCatalog() ? sessionManager.getVinmarkToken() == null
                    : !sessionManager.isLoggedIn()) {
                Toast.makeText(getContext(), "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show();
                return;
            }

            // Manually toggle because we removed auto-toggle from Adapter
            product.setFavorite(!product.isFavorite());
            productAdapter.notifyDataSetChanged();

            String productId = product.get_id() != null ? product.get_id() : product.getId();
            editedFavorites.add(productId);
            if (product.isFavorite()) {
                WishlistManager.getInstance(getContext()).addToWishlist(productId, new WishlistManager.WishlistCallback<WishlistResponse>() {
                    @Override
                    public void onSuccess(WishlistResponse result) {
                        Toast.makeText(getContext(), "Đã thêm vào yêu thích: " + product.getName(), Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        product.setFavorite(false);
                        productAdapter.notifyDataSetChanged();
                        Toast.makeText(getContext(), "Lỗi: " + message, Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                WishlistManager.getInstance(getContext()).removeFromWishlist(productId, new WishlistManager.WishlistCallback<WishlistResponse>() {
                    @Override
                    public void onSuccess(WishlistResponse result) {
                        Toast.makeText(getContext(), "Đã xóa khỏi yêu thích: " + product.getName(), Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String message) {
                        product.setFavorite(true);
                        productAdapter.notifyDataSetChanged();
                        Toast.makeText(getContext(), "Lỗi: " + message, Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
        productAdapter.setBuyListener(product ->
                com.project.muse_android.cart.VinmarkQuantitySheet.show(requireContext(), product,
                        () -> {
                            if (getActivity() instanceof com.project.muse_android.main.MainActivity) {
                                ((com.project.muse_android.main.MainActivity) requireActivity()).refreshVinmarkCartBadge();
                            }
                        }));
        binding.rvProducts.setAdapter(productAdapter);

        // Ta tạm thời gỡ bỏ LayoutAnimation để kiểm tra hiển thị thuần túy
        binding.rvProducts.setLayoutAnimation(null);
    }

    private void setupViewPager() {
        bannerAdapter = new BannerAdapter(bannerList);
        binding.vpBanners.setAdapter(bannerAdapter);
        binding.vpBanners.registerOnPageChangeCallback(new androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                updateBannerPosition(position);
            }

            @Override public void onPageScrollStateChanged(int state) {
                slideHandler.removeCallbacks(sliderRunnable);
                if (state == androidx.viewpager2.widget.ViewPager2.SCROLL_STATE_IDLE) scheduleBannerSlide();
            }
        });
    }

    private void updateBannerPosition(int position) {
        if (binding == null) return;
        binding.bannerPosition.setVisibility(bannerList.size() > 1 ? View.VISIBLE : View.GONE);
        binding.bannerPosition.setText((position + 1) + " / " + bannerList.size());
    }

    private void scheduleBannerSlide() {
        slideHandler.removeCallbacks(sliderRunnable);
        if (binding != null && bannerList.size() > 1 && isResumed()
                && binding.vpBanners.getScrollState() == androidx.viewpager2.widget.ViewPager2.SCROLL_STATE_IDLE) {
            slideHandler.postDelayed(sliderRunnable, 3000);
        }
    }

    private void setupTabInteraction() {
        binding.tabHot.setOnClickListener(v -> switchTab(0));
        binding.tabNew.setOnClickListener(v -> switchTab(1));
        styleTabs();
    }

    private void styleTabs() {
        binding.tabHot.setSelected(selectedTab == 0);
        binding.tabNew.setSelected(selectedTab == 1);
    }

    private void switchTab(int index) {
        selectedTab = index;
        styleTabs();
        if (productRead == null && binding.btnRetry.getVisibility() != View.VISIBLE) updateProductList();
    }

    private void updateStatusBar() {
        if (!isResumed() || binding == null) return;
        android.view.Window window = requireActivity().getWindow();
        boolean lightBackground = binding.nestedScrollView.getScrollY() > binding.header.getHeight() / 2;
        androidx.core.view.WindowCompat.getInsetsController(window, window.getDecorView())
                .setAppearanceLightStatusBars(lightBackground);
    }

    private void loadDeliveryAddress() {
        binding.deliveryText.setText(R.string.vinmark_home_address);
        binding.deliveryLocation.setContentDescription(getString(R.string.vinmark_home_choose_address));
        String token = new SessionManager(requireContext()).getVinmarkToken();
        if (!HomeApiClient.usesVinmarkCatalog() || token == null) return;
        HomeApiClient.getCatalogApiService().getAddresses("Bearer " + token).enqueue(new Callback<List<com.project.models.VinmarkAddress>>() {
            @Override public void onResponse(Call<List<com.project.models.VinmarkAddress>> call, Response<List<com.project.models.VinmarkAddress>> response) {
                if (binding == null || !token.equals(new SessionManager(requireContext()).getVinmarkToken())
                        || !response.isSuccessful() || response.body() == null) return;
                for (com.project.models.VinmarkAddress address : response.body()) {
                    if (address.primary) {
                        binding.deliveryText.setText(address.location());
                        binding.deliveryLocation.setContentDescription(
                                getString(R.string.vinmark_home_delivery_to, address.location()));
                        break;
                    }
                }
            }
            @Override public void onFailure(Call<List<com.project.models.VinmarkAddress>> call, Throwable error) { }
        });
    }

    private void productError(int status, Throwable error) {
        if (binding == null) return;
        binding.productLoading.setVisibility(View.GONE);
        binding.productStatus.setText(VinmarkRead.connectionMessage(requireContext(), status, error)
                + " Chưa tải được sản phẩm.");
        binding.productStatus.setVisibility(View.VISIBLE);
        binding.btnRetry.setVisibility(View.VISIBLE);
    }
    private void updateProductList() {
        if (binding == null) return;
        displayProducts.clear();

        List<Product> source;
        if (selectedTab == 0) {
            source = hotProducts;
        } else {
            source = newProducts;
        }

        int limit = HomeApiClient.usesVinmarkCatalog() ? Math.min(source.size(), HOME_PRODUCT_LIMIT) : source.size();
        displayProducts.addAll(source.subList(0, limit));
        binding.productLoading.setVisibility(View.GONE);
        binding.btnRetry.setVisibility(View.GONE);
        binding.productStatus.setText("Chưa có sản phẩm trong mục này.");
        binding.productStatus.setVisibility(source.isEmpty() ? View.VISIBLE : View.GONE);
        Log.d("HomeFragment", "Cập nhật hiển thị: " + displayProducts.size() + " items cho tab " + selectedTab);

        if (productAdapter != null) {
            productAdapter.notifyDataSetChanged();
            // Đảm bảo RV hiển thị và có alpha = 1
            binding.rvProducts.setAlpha(1.0f);
            binding.rvProducts.setVisibility(View.VISIBLE);
            binding.rvProducts.post(() -> {
                if (binding == null) return;
                binding.rvProducts.requestLayout();
                Log.d("HomeFragment", "RV requestLayout called");
            });
        }
    }

    private void setupClickEffects() {
        binding.searchBar.setOnClickListener(v -> startActivity(new Intent(requireContext(),
                HomeApiClient.usesVinmarkCatalog() ? com.project.muse_android.search.VinmarkSearchActivity.class
                        : SearchActivity.class)));
    }

    private void loadBanners() {
        if (bannerRead != null) return;
        bannerRead = HomeApiClient.usesVinmarkCatalog()
                ? HomeApiClient.getCatalogApiService().getBanners() : homeApiService.getBanners();
        bannerRead.enqueue(new Callback<List<Banner>>() {
            @Override public void onResponse(Call<List<Banner>> call, Response<List<Banner>> response) {
                if (call != bannerRead || binding == null) return;
                bannerRead = null;
                if (!response.isSuccessful() || response.body() == null) return;
                bannerList.clear();
                for (Banner banner : response.body()) {
                    if (banner != null && banner.getImage() != null && !banner.getImage().isEmpty()
                            && (banner.getStatus() == null || "active".equalsIgnoreCase(banner.getStatus()))) {
                        bannerList.add(banner);
                    }
                }
                bannerAdapter.notifyDataSetChanged();
                binding.bannerSection.setVisibility(bannerList.isEmpty() ? View.GONE : View.VISIBLE);
                binding.vpBanners.setCurrentItem(0, false);
                updateBannerPosition(0);
                scheduleBannerSlide();
            }
            @Override public void onFailure(Call<List<Banner>> call, Throwable error) {
                if (call == bannerRead) bannerRead = null;
            }
        });
    }

    private void loadCategories() {
        if (binding == null) return;
        if (categoryRead != null) categoryRead.cancel();
        binding.categoryStatus.setVisibility(View.VISIBLE);
        binding.categoryStatus.setText("Đang tải danh mục…");
        binding.categoryStatus.setOnClickListener(null);
        binding.categoryStatus.setClickable(false);
        Call<List<Category>> request = HomeApiClient.getCatalogApiService().getCategories();
        Callback<List<Category>> callback = new Callback<List<Category>>() {
            @Override
            public void onResponse(Call<List<Category>> call, Response<List<Category>> response) {
                if (binding == null) return;
                categoryRead = null;
                if (response.isSuccessful() && response.body() != null) {
                    allCategories.clear();

                    for (Category cat : response.body()) {
                        String status = cat.getStatus();
                        if (status == null || "active".equalsIgnoreCase(status) || "featured".equalsIgnoreCase(status)) {
                            allCategories.add(cat);
                        }
                    }

                    updateCategoryList();
                    binding.categoryStatus.setText(R.string.vinmark_home_no_categories);
                    binding.categoryStatus.setVisibility(allCategories.isEmpty() ? View.VISIBLE : View.GONE);
                } else {
                    categoryError(response.code(), null);
                }
            }
            @Override
            public void onFailure(Call<List<Category>> call, Throwable t) {
                categoryRead = null;
                if (binding != null) categoryError(0, t);
            }
        };
        if (HomeApiClient.usesVinmarkCatalog()) {
            categoryRead = new VinmarkRead<>(request, callback);
        } else {
            request.enqueue(callback);
        }
    }

    private void categoryError(int status, Throwable error) {
        binding.categoryStatus.setText(VinmarkRead.connectionMessage(requireContext(), status, error)
                + " Chạm để tải lại danh mục.");
        binding.categoryStatus.setOnClickListener(v -> loadCategories());
    }

    private void updateCategoryList() {
        if (binding == null) return;
        categoryList.clear();
        categoryList.addAll(allCategories.subList(0, Math.min(HOME_CATEGORY_LIMIT, allCategories.size())));
        GridLayoutManager categories = (GridLayoutManager) binding.rvCategories.getLayoutManager();
        categories.setSpanCount(Math.max(1, Math.min(HOME_CATEGORY_COLUMNS, categoryList.size())));
        categoryAdapter.notifyDataSetChanged();
    }

    private void loadProducts() {
        if (productRead != null) productRead.cancel();
        if (wishlistRead != null) wishlistRead.cancel();
        editedFavorites.clear();
        boolean vinmark = HomeApiClient.usesVinmarkCatalog();
        binding.productLoading.setVisibility(allProducts.isEmpty() ? View.VISIBLE : View.GONE);
        binding.productStatus.setText("Đang kết nối để tải sản phẩm…");
        binding.productStatus.setVisibility(allProducts.isEmpty() ? View.VISIBLE : View.GONE);
        binding.btnRetry.setVisibility(View.GONE);
        Call<List<Product>> request = HomeApiClient.getCatalogApiService().searchProducts(null);
        Callback<List<Product>> callback = new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (binding == null) return;
                productRead = null;
                if (response.isSuccessful() && response.body() != null) {
                    List<Product> products = response.body();
                    Log.d("HomeFragment", "Tải thành công " + products.size() + " sản phẩm");

                    allProducts.clear();
                    for (Product p : products) {
                        // Chỉ lấy sản phẩm có trạng thái "active"
                        if (p.getStatus() == null || "active".equalsIgnoreCase(p.getStatus())) {
                            allProducts.add(p);
                        }
                    }

                    if (vinmark) {
                        processProductsAndDisplay();
                        loadVinmarkFavorites();
                        return;
                    }

                    // Sync favorites with wishlist API if logged in
                    WishlistManager.getInstance(getContext()).getWishlist(new WishlistManager.WishlistCallback<List<Product>>() {
                        @Override
                        public void onSuccess(List<Product> wishlist) {
                            for (Product p : allProducts) {
                                String pId = p.get_id() != null ? p.get_id() : p.getId();
                                boolean isFav = false;
                                for (Product fav : wishlist) {
                                    String favId = fav.get_id() != null ? fav.get_id() : fav.getId();
                                    if (pId.equals(favId)) {
                                        isFav = true;
                                        break;
                                    }
                                }
                                p.setFavorite(isFav);
                            }
                            processProductsAndDisplay();
                        }

                        @Override
                        public void onError(String message) {
                            for (Product p : allProducts) {
                                p.setFavorite(false);
                            }
                            processProductsAndDisplay();
                        }
                    });
                } else {
                    productError(response.code(), null);
                }
            }
            @Override
            public void onFailure(Call<List<Product>> call, Throwable t) {
                if (binding == null) return;
                productRead = null;
                Log.e("HomeFragment", "Lỗi: ", t);
                productError(0, t);
            }
        };
        if (vinmark) productRead = new VinmarkRead<>(request, callback);
        else request.enqueue(callback);
    }

    private void loadVinmarkFavorites() {
        String auth = HomeApiClient.catalogAuthorization(requireContext());
        if (auth == null) return;
        wishlistRead = HomeApiClient.getCatalogApiService().getWishlist(auth);
        wishlistRead.enqueue(new Callback<List<Product>>() {
            @Override public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (binding == null || call.isCanceled() || call != wishlistRead
                        || !auth.equals(HomeApiClient.catalogAuthorization(requireContext()))
                        || !response.isSuccessful() || response.body() == null) return;
                Set<String> favorites = new HashSet<>();
                for (Product favorite : response.body()) favorites.add(favorite.getId());
                for (Product product : allProducts) {
                    if (!editedFavorites.contains(product.getId())) {
                        product.setFavorite(favorites.contains(product.getId()));
                    }
                }
                productAdapter.notifyDataSetChanged();
            }

            @Override public void onFailure(Call<List<Product>> call, Throwable error) {}
        });
    }

    private void processProductsAndDisplay() {
        if (binding == null) return;
        // 1. Sắp xếp NỔI BẬT (theo lượt bán) - Lấy tối đa 10 sản phẩm
        hotProducts.clear();
        List<Product> sortedHot = new ArrayList<>(allProducts);
        Collections.sort(sortedHot, (p1, p2) -> Integer.compare(p2.getSoldCount(), p1.getSoldCount()));
        if (HomeApiClient.usesVinmarkCatalog()) {
            for (Product product : sortedHot) {
                if (product.hasSale() && product.getStock() > 0) hotProducts.add(product);
            }
        }
        for (Product product : sortedHot) {
            if (hotProducts.size() >= 20) break;
            if (!hotProducts.contains(product)) hotProducts.add(product);
        }

        // 2. Sắp xếp MỚI (theo ID) - Lấy tối đa 10 sản phẩm mới nhất
        newProducts.clear();
        List<Product> sortedNew = new ArrayList<>(allProducts);
        Collections.sort(sortedNew, (p1, p2) -> {
            String id1 = p1.get_id() != null ? p1.get_id() : "";
            String id2 = p2.get_id() != null ? p2.get_id() : "";
            if (HomeApiClient.usesVinmarkCatalog()) {
                try { return Long.compare(Long.parseLong(id2), Long.parseLong(id1)); }
                catch (NumberFormatException ignored) { }
            }
            return id2.compareTo(id1);
        });
        int newLimit = Math.min(sortedNew.size(), 20);
        newProducts.addAll(sortedNew.subList(0, newLimit));

        updateProductList();
    }

    private void checkAndShowNewMemberOffer() {
        if (isAdded() && getContext() != null) {
            SessionManager sessionManager = new SessionManager(requireContext());
            
            // Chỉ hiện nếu: 
            // 1. Chưa đăng nhập
            // 2. Chưa tick "Không hiện lại"
            // 3. Vừa mới hoàn thành onboarding (lần đầu tải app)
            // 4. Chưa hiện trong session này
            if (!sessionManager.isLoggedIn() 
                    && !sessionManager.isDontShowOfferAgain() 
                    && sessionManager.shouldShowOffer() 
                    && !isOfferDialogShownInSession) {
                
                isOfferDialogShownInSession = true;
                // Sau khi chuẩn bị hiện thì tắt flag đi để lần sau vào lại Home không hiện nữa
                sessionManager.setShouldShowOffer(false);

                NewMemberOfferBottomSheet offerBottomSheet = NewMemberOfferBottomSheet.newInstance();
                offerBottomSheet.show(getParentFragmentManager(), "NewMemberOfferBottomSheet");
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (productRead != null) productRead.cancel();
        productRead = null;
        if (categoryRead != null) categoryRead.cancel();
        if (wishlistRead != null) wishlistRead.cancel();
        categoryRead = null;
        if (bannerRead != null) bannerRead.cancel();
        bannerRead = null;
        slideHandler.removeCallbacks(sliderRunnable);
        binding = null;
    }
}




