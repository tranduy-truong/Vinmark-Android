package com.project.muse_android.main;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import androidx.core.content.ContextCompat;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.snackbar.Snackbar;
import com.project.models.Notification;
import com.project.models.User;
import com.project.muse_android.R;
import com.project.muse_android.auth.AuthActivity;
import com.project.muse_android.databinding.ActivityMainBinding;
import com.project.muse_android.notification.NotificationScreenActivity;
import com.project.network.ApiClient;
import com.project.network.HomeApiClient;
import com.project.network.VinmarkRead;
import com.project.utils.SessionManager;
import com.project.utils.ViewUtils;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private int cartBadgeRequest;
    private String cartBadgeAuth;
    private NavController navController;
    private float dX, dY;
    private ObjectAnimator aiFloatAnim;
    private SessionManager sessionManager;
    private VinmarkRead<User> sessionRead;
    private Snackbar sessionNotice;
    private final Runnable sessionConnecting = () -> showSessionNotice("Đang kết nối để kiểm tra phiên…", false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        sessionManager = new SessionManager(this);
        if (!com.project.network.HomeApiClient.usesVinmarkCatalog() && sessionManager.isFirstLaunch()) {
            android.util.Log.d("MUSE_NAV", "First launch! Redirecting to AuthActivity from MainActivity");
            Intent intent = new Intent(this, AuthActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        showMain(savedInstanceState);
    }

    private void checkVinmarkSession() {
        String token = sessionManager.getVinmarkToken();
        if (token == null || sessionRead != null || binding == null) return;
        binding.getRoot().postDelayed(sessionConnecting, 900);
        sessionRead = new VinmarkRead<>(HomeApiClient.getCatalogApiService().getProfile("Bearer " + token),
                new Callback<User>() {
                    @Override
                    public void onResponse(Call<User> call, Response<User> response) {
                        finishSessionCheck();
                        if (!token.equals(sessionManager.getVinmarkToken())) return;
                        if (response.code() == 401 && sessionManager.clearInvalidVinmarkSession(token)) {
                            refreshVinmarkCartBadge();
                            Snackbar.make(binding.getRoot(), "Phiên đã hết hạn. Vui lòng đăng nhập lại.",
                                            Snackbar.LENGTH_LONG)
                                    .setAnchorView(binding.bottomNavigationView)
                                    .setAction("Đăng nhập", view -> {
                                        Intent intent = new Intent(MainActivity.this, AuthActivity.class);
                                        intent.putExtra("from_profile", true);
                                        startActivity(intent);
                                    }).show();
                        } else if (!response.isSuccessful() || response.body() == null) {
                            showSessionNotice(VinmarkRead.connectionMessage(MainActivity.this, response.code(), null)
                                    + " Phiên đăng nhập vẫn được giữ.", true);
                        }
                    }

                    @Override
                    public void onFailure(Call<User> call, Throwable error) {
                        finishSessionCheck();
                        if (token.equals(sessionManager.getVinmarkToken())) {
                            showSessionNotice(VinmarkRead.connectionMessage(MainActivity.this, 0, error)
                                    + " Phiên đăng nhập vẫn được giữ.", true);
                        }
                    }
                });
    }

    private void showSessionNotice(String message, boolean retry) {
        if (sessionNotice != null) sessionNotice.dismiss();
        sessionNotice = Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_INDEFINITE)
                .setAnchorView(binding.bottomNavigationView);
        if (retry) sessionNotice.setAction("Thử lại", view -> checkVinmarkSession());
        sessionNotice.show();
    }

    private void finishSessionCheck() {
        sessionRead = null;
        binding.getRoot().removeCallbacks(sessionConnecting);
        if (sessionNotice != null) sessionNotice.dismiss();
        sessionNotice = null;
    }

    private void showMain(Bundle savedInstanceState) {
        // Edge-to-edge support (Dùng chuẩn Android mới)
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if (com.project.network.HomeApiClient.usesVinmarkCatalog()) {
            getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
            getWindow().setNavigationBarColor(android.graphics.Color.WHITE);
            binding.bottomNavigationView.getMenu().clear();
            binding.bottomNavigationView.inflateMenu(R.menu.vinmark_bottom_nav);
            android.content.res.ColorStateList colors = ContextCompat.getColorStateList(this, R.color.vinmark_nav_color);
            binding.bottomNavigationView.setItemIconTintList(colors);
            binding.bottomNavigationView.setItemTextColor(colors);
            binding.bottomNavigationView.setItemActiveIndicatorEnabled(true);
            binding.bottomNavigationView.setItemActiveIndicatorColor(
                    android.content.res.ColorStateList.valueOf(com.project.muse_android.ui.VinmarkUi.LEAF));
            binding.bottomNavigationView.setElevation(com.project.muse_android.ui.VinmarkUi.dp(this, 3));
        }

        // Sử dụng Helper để tự động đẩy Bottom Nav lên trên Navigation Bar của hệ thống
        ViewUtils.applySystemBarsPadding(binding.bottomNavigationView, false, true);

        NavHostFragment navHostFragment =
                (NavHostFragment) getSupportFragmentManager()
                        .findFragmentById(R.id.nav_host_fragment);

        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();

            NavigationUI.setupWithNavController(
                    binding.bottomNavigationView,
                    navController
            );
            boolean vinmark = com.project.network.HomeApiClient.usesVinmarkCatalog();

            // Chặn sự kiện click vào Profile/Notification
            binding.bottomNavigationView.setOnItemSelectedListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.navigation_profile) {
                    if (vinmark ? sessionManager.getVinmarkToken() == null : !sessionManager.isLoggedIn()) {
                        Intent intent = new Intent(MainActivity.this, AuthActivity.class);
                        intent.putExtra("from_profile", true);
                        startActivity(intent);
                        return false;
                    }
                }

                if (itemId == R.id.navigation_notification) {
                    return NavigationUI.onNavDestinationSelected(item, navController);
                }
                
                // Sử dụng NavigationUI để xử lý chuyển trang và quản lý backstack
                boolean handled = NavigationUI.onNavDestinationSelected(item, navController);
                if (!handled && itemId == R.id.navigation_home) {
                    return true;
                }
                return handled;
            });

            setupDraggableAI();
            startAIFloatingAnimation();

            // Ẩn/hiện bong bóng AI tùy theo fragment và đảm bảo hiện lại Bottom Nav
            navController.addOnDestinationChangedListener((controller, destination, arguments) -> {
                if (vinmark) {
                    androidx.core.view.WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
                    bars.setAppearanceLightStatusBars(destination.getId() != R.id.navigation_home);
                }
                boolean insetContent = (vinmark && destination.getId() == R.id.navigation_home)
                        || destination.getId() == R.id.navigation_orders
                        || destination.getId() == R.id.navigation_vinmark_cart
                        || destination.getId() == R.id.navigation_vinmark_account;
                binding.bottomNavigationView.post(() -> {
                    android.view.ViewGroup.MarginLayoutParams params =
                            (android.view.ViewGroup.MarginLayoutParams) binding.navHostFragment.getLayoutParams();
                    params.bottomMargin = insetContent ? binding.bottomNavigationView.getHeight() : 0;
                    binding.navHostFragment.setLayoutParams(params);
                });
                if (vinmark || destination.getId() == R.id.navigation_ai) {
                    binding.btnAIDraggable.setVisibility(View.GONE);
                } else {
                    binding.btnAIDraggable.setVisibility(View.VISIBLE);
                }
                
                if (destination.getId() == R.id.navigation_wishlist || (vinmark
                        && (destination.getId() == R.id.navigation_edit_profile
                        || destination.getId() == R.id.navigation_settings))) {
                    binding.bottomNavigationView.setVisibility(View.GONE);
                } else {
                    binding.bottomNavigationView.setVisibility(View.VISIBLE);
                    binding.bottomNavigationView.animate().translationY(0).setDuration(300).start();
                }
            });

            handleIntent(getIntent());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (binding != null && HomeApiClient.usesVinmarkCatalog()) {
            checkVinmarkSession();
            refreshVinmarkCartBadge();
        }
        updateNotificationBadge();
    }

    @Override protected void onStop() {
        if (binding != null) {
            if (sessionRead != null) sessionRead.cancel();
            finishSessionCheck();
        }
        super.onStop();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    public void refreshVinmarkCartBadge() {
        if (binding == null || !HomeApiClient.usesVinmarkCatalog()) return;
        String auth = HomeApiClient.catalogAuthorization(this);
        if (!java.util.Objects.equals(cartBadgeAuth, auth)) {
            binding.bottomNavigationView.removeBadge(R.id.navigation_vinmark_cart);
            cartBadgeAuth = auth;
        }
        int request = ++cartBadgeRequest;
        com.project.muse_android.cart.VinmarkQuantitySheet.readCartCount(this, count -> {
            if (isDestroyed() || request != cartBadgeRequest
                    || !java.util.Objects.equals(auth, HomeApiClient.catalogAuthorization(this))) return;
            if (count <= 0) {
                binding.bottomNavigationView.removeBadge(R.id.navigation_vinmark_cart);
                return;
            }
            BadgeDrawable badge = binding.bottomNavigationView.getOrCreateBadge(R.id.navigation_vinmark_cart);
            badge.setMaxCharacterCount(3);
            badge.setNumber(count);
            badge.setBackgroundColor(ContextCompat.getColor(this, R.color.vinmark_green_dark));
            badge.setBadgeTextColor(android.graphics.Color.WHITE);
        });
    }

    public void updateNotificationBadge() {
        if (binding == null || com.project.network.HomeApiClient.usesVinmarkCatalog()) return;
        if (!sessionManager.isLoggedIn()) {
            binding.bottomNavigationView.removeBadge(R.id.navigation_notification);
            return;
        }

        String userId = sessionManager.getUserId();
        String token = "Bearer " + sessionManager.getToken();
        android.util.Log.d("NotificationBadge", "updateNotificationBadge: userId=" + userId + ", token=" + token);
        ApiClient.INSTANCE.getInstance().getNotifications(token, userId).enqueue(new Callback<com.project.models.NotificationResponse>() {
            @Override
            public void onResponse(@NonNull Call<com.project.models.NotificationResponse> call, @NonNull Response<com.project.models.NotificationResponse> response) {
                android.util.Log.d("NotificationBadge", "onResponse: code=" + response.code() + ", isSuccessful=" + response.isSuccessful());
                int unreadCount = 0;
                
                // Server notifications
                if (response.isSuccessful() && response.body() != null && response.body().getData() != null) {
                    android.util.Log.d("NotificationBadge", "Server notifications fetched: " + response.body().getData().size());
                    for (Notification n : response.body().getData()) {
                        String nType = n.getType() != null ? n.getType().toLowerCase().trim() : "";
                        boolean isTabType = nType.equals("promotion") || nType.equals("stock") 
                                || nType.equals("system") || nType.equals("review") 
                                || nType.equals("order");
                                
                        if (isTabType && "unread".equalsIgnoreCase(n.getStatus())) {
                            unreadCount++;
                        }
                    }
                    android.util.Log.d("NotificationBadge", "Server unreadCount (3 tabs): " + unreadCount);
                } else {
                    try {
                        String err = response.errorBody() != null ? response.errorBody().string() : "empty";
                        android.util.Log.e("NotificationBadge", "Server error body: " + err);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
                
                // Local notifications
                List<Notification> locals = sessionManager.getLocalNotifications();
                android.util.Log.d("NotificationBadge", "Local notifications found: " + locals.size());
                for (Notification n : locals) {
                    String nType = n.getType() != null ? n.getType().toLowerCase().trim() : "";
                    boolean isTabType = nType.equals("promotion") || nType.equals("stock") 
                            || nType.equals("system") || nType.equals("review") 
                            || nType.equals("order");
                            
                    android.util.Log.d("NotificationBadge", "Local Notification: title=" + n.getTitle() + ", status=" + n.getStatus());
                    if (isTabType && "unread".equalsIgnoreCase(n.getStatus())) {
                        unreadCount++;
                    }
                }

                android.util.Log.d("NotificationBadge", "Final unreadCount = " + unreadCount);

                final int finalUnreadCount = unreadCount;
                binding.bottomNavigationView.post(() -> {
                    if (finalUnreadCount > 0) {
                        BadgeDrawable badge = binding.bottomNavigationView.getOrCreateBadge(R.id.navigation_notification);
                        badge.setNumber(finalUnreadCount);
                        badge.setBackgroundColor(ContextCompat.getColor(MainActivity.this, R.color.error_500));
                        badge.setBadgeTextColor(ContextCompat.getColor(MainActivity.this, R.color.white));
                        badge.setVisible(true);
                    } else {
                        binding.bottomNavigationView.removeBadge(R.id.navigation_notification);
                    }
                });
            }

            @Override
            public void onFailure(@NonNull Call<com.project.models.NotificationResponse> call, @NonNull Throwable t) {
                android.util.Log.e("NotificationBadge", "API request failed: " + t.getMessage(), t);
            }
        });
    }

    public void openCategoryMenu() {
        androidx.fragment.app.FragmentManager fragments = getSupportFragmentManager();
        if (fragments.isStateSaved() || fragments.findFragmentByTag("vinmark_category_menu") != null) return;
        new com.project.muse_android.explore.CategoryMenuDialog().showNow(fragments, "vinmark_category_menu");
    }

    public void showVinmarkHome() {
        binding.bottomNavigationView.setSelectedItemId(R.id.navigation_home);
    }

    public boolean openVinmarkCart() {
        if (!com.project.network.HomeApiClient.usesVinmarkCatalog()) return false;
        binding.bottomNavigationView.setSelectedItemId(R.id.navigation_vinmark_cart);
        return true;
    }

    private void handleIntent(Intent intent) {
            if (intent == null || navController == null) return;
    
            if (intent.getBooleanExtra("select_profile", false)) {
                binding.bottomNavigationView.setSelectedItemId(com.project.network.HomeApiClient.usesVinmarkCatalog()
                        ? R.id.navigation_vinmark_account : R.id.navigation_profile);
                intent.removeExtra("select_profile");
            } else if (intent.getBooleanExtra("open_home", false)) {
                navController.navigate(R.id.navigation_home);
                intent.removeExtra("open_home");
            } else if (intent.getBooleanExtra("open_orders", false)) {
                binding.bottomNavigationView.setSelectedItemId(R.id.navigation_orders);
                intent.removeExtra("open_orders");
            } else if (intent.getBooleanExtra("open_cart", false)) {
                if (!openVinmarkCart()) navController.navigate(R.id.navigation_cart);
                intent.removeExtra("open_cart");
            } else if (intent.getBooleanExtra("open_explore", false)) {
                navController.navigate(R.id.navigation_explore);
                intent.removeExtra("open_explore");
            } else if (intent.getBooleanExtra("open_ai_hub", false)) {
                navController.navigate(R.id.navigation_ai);
                intent.removeExtra("open_ai_hub");
            } else if (intent.hasExtra("category_id")) {
                String categoryId = intent.getStringExtra("category_id");
                if (categoryId != null) {
                    Intent catIntent = new Intent(this, com.project.muse_android.product.CategoryProductsActivity.class);
                    catIntent.putExtra("category_id", categoryId);
                    startActivity(catIntent);
                    intent.removeExtra("category_id");
                }
            }
        }
   

    private void setupDraggableAI() {
        binding.btnAIDraggable.setOnTouchListener(new View.OnTouchListener() {
            private float initialTouchX, initialTouchY;
            private float lastX, lastY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        stopAIFloatingAnimation();
                        v.animate().cancel();
                        v.setTranslationY(0f);
                        
                        android.view.ViewGroup.MarginLayoutParams params = (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
                        if (params instanceof androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
                            androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams lp = (androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) params;
                            if (lp.gravity != (android.view.Gravity.TOP | android.view.Gravity.START)) {
                                params.leftMargin = (int) v.getX();
                                params.topMargin = (int) v.getY();
                                params.rightMargin = 0;
                                params.bottomMargin = 0;
                                lp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
                                v.setLayoutParams(params);
                            }
                        }
                        
                        lastX = event.getRawX();
                        lastY = event.getRawY();
                        initialTouchX = event.getRawX();
                        initialTouchY = event.getRawY();
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float deltaX = event.getRawX() - lastX;
                        float deltaY = event.getRawY() - lastY;
                        
                        android.view.ViewGroup.MarginLayoutParams moveParams = (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
                        if (moveParams instanceof androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
                            androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams lp = (androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) moveParams;
                            lp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
                        }
                        
                        moveParams.leftMargin += deltaX;
                        moveParams.topMargin += deltaY;
                        
                        View parent = (View) v.getParent();
                        if (parent != null) {
                            int parentWidth = parent.getWidth();
                            int parentHeight = parent.getHeight();
                            float density = getResources().getDisplayMetrics().density;
                            
                            int maxLeft = parentWidth - v.getWidth();
                            int topBound = (int) (50 * density);
                            int bottomBound = parentHeight - v.getHeight() - (int) (160 * density);
                            
                            if (moveParams.leftMargin < 0) moveParams.leftMargin = 0;
                            if (moveParams.leftMargin > maxLeft) moveParams.leftMargin = maxLeft;
                            if (moveParams.topMargin < topBound) moveParams.topMargin = topBound;
                            if (moveParams.topMargin > bottomBound) moveParams.topMargin = bottomBound;
                        }
                        
                        v.setLayoutParams(moveParams);
                        lastX = event.getRawX();
                        lastY = event.getRawY();
                        return true;

                    case MotionEvent.ACTION_UP:
                        float finalX = event.getRawX();
                        float finalY = event.getRawY();
                        double distance = Math.sqrt(Math.pow(finalX - initialTouchX, 2) + Math.pow(finalY - initialTouchY, 2));

                        if (distance < 10) {
                            v.performClick();
                            showAIOptionsPopup(v);
                            startAIFloatingAnimation();
                        } else {
                            View p = (View) v.getParent();
                            int pWidth = p != null ? p.getWidth() : 0;
                            float dens = getResources().getDisplayMetrics().density;
                            float margin = 16 * dens;
                            
                            float destX;
                            if (v.getX() + v.getWidth() / 2f < pWidth / 2f) {
                                destX = margin;
                            } else {
                                destX = pWidth - v.getWidth() - margin;
                            }
                            
                            v.animate()
                             .x(destX)
                             .setDuration(250)
                             .setInterpolator(new android.view.animation.DecelerateInterpolator())
                             .withEndAction(() -> {
                                 android.view.ViewGroup.MarginLayoutParams endParams = (android.view.ViewGroup.MarginLayoutParams) v.getLayoutParams();
                                 if (endParams instanceof androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) {
                                     androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams lp = (androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams) endParams;
                                     lp.gravity = android.view.Gravity.TOP | android.view.Gravity.START;
                                 }
                                 endParams.leftMargin = (int) destX;
                                 endParams.topMargin = (int) v.getY();
                                 endParams.rightMargin = 0;
                                 endParams.bottomMargin = 0;
                                 v.setLayoutParams(endParams);
                                 v.setTranslationX(0f);
                                 v.setTranslationY(0f);
                                 
                                 startAIFloatingAnimation();
                             })
                             .start();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void startAIFloatingAnimation() {
        if (aiFloatAnim != null && aiFloatAnim.isRunning()) return;

        aiFloatAnim = ObjectAnimator.ofFloat(binding.btnAIDraggable, "translationY", -20f, 20f);
        aiFloatAnim.setDuration(1500);
        aiFloatAnim.setRepeatMode(ValueAnimator.REVERSE);
        aiFloatAnim.setRepeatCount(ValueAnimator.INFINITE);
        aiFloatAnim.setInterpolator(new DecelerateInterpolator());
        aiFloatAnim.start();
    }

    private void stopAIFloatingAnimation() {
        if (aiFloatAnim != null) {
            aiFloatAnim.cancel();
        }
    }

    private void showAIOptionsPopup(View anchor) {
        View popupView = android.view.LayoutInflater.from(this).inflate(R.layout.layout_ai_options, null);
        final android.widget.PopupWindow popupWindow = new android.widget.PopupWindow(
                popupView,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );
        popupWindow.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        popupWindow.setElevation(8f);

        popupView.findViewById(R.id.btnOptionAiHub).setOnClickListener(v -> {
            popupWindow.dismiss();
            navController.navigate(R.id.navigation_ai);
        });

        popupView.findViewById(R.id.btnOptionChatShop).setOnClickListener(v -> {
            popupWindow.dismiss();
            android.content.Intent intent = new android.content.Intent(MainActivity.this, com.project.muse_android.profile.ShopChatActivity.class);
            startActivity(intent);
        });

        // Measure popup size
        popupView.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int popupHeight = popupView.getMeasuredHeight();
        int popupWidth = popupView.getMeasuredWidth();

        // Calculate screen coordinates
        int[] location = new int[2];
        anchor.getLocationOnScreen(location);
        int x = location[0] + (anchor.getWidth() - popupWidth) / 2;
        int y = location[1] - popupHeight - 16; // 16dp spacing above the bubble

        popupWindow.showAtLocation(anchor, android.view.Gravity.NO_GRAVITY, x, y);
    }
}







