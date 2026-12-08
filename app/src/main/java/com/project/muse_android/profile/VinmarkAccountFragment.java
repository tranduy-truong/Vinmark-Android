package com.project.muse_android.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.fragment.app.Fragment;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;
import com.bumptech.glide.Glide;
import com.project.models.User;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.auth.AuthActivity;
import com.project.muse_android.address.VinmarkAddressesActivity;
import com.project.muse_android.dialog.LogoutDialog;
import com.project.network.HomeApiClient;
import com.project.utils.SessionManager;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VinmarkAccountFragment extends Fragment {
    private static final int INK = VinmarkUi.INK;
    private static final int MUTED = VinmarkUi.MUTED;
    private static final int GREEN = VinmarkUi.FOREST;
    private LinearLayout content;
    private SessionManager session;
    private Call<User> profileRequest;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle state) {
        session = new SessionManager(requireContext());
        LinearLayout root = column();
        root.setBackgroundColor(VinmarkUi.PAPER);
        LinearLayout header = VinmarkUi.toolbar(requireContext(), "Tài khoản", null);
        VinmarkUi.topInset(header);
        root.addView(header);
        ScrollView scroll = new ScrollView(requireContext());
        content = column();
        content.setPadding(dp(12), dp(12), dp(12), dp(16));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    @Override public void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        if (profileRequest != null) profileRequest.cancel();
        content.removeAllViews();
        String token = session.getVinmarkToken();
        if (token == null) {
            LinearLayout guest = group("Đăng nhập để quản lý tài khoản");
            row(guest, R.drawable.ic_vinmark_account, "Đăng nhập",
                    () -> startActivity(new Intent(requireContext(), AuthActivity.class).putExtra("from_profile", true)));
            support(null);
            return;
        }
        group("Đang kết nối để tải tài khoản…");
        profileRequest = HomeApiClient.getCatalogApiService().getProfile("Bearer " + token);
        profileRequest.enqueue(new Callback<User>() {
            @Override public void onResponse(Call<User> call, Response<User> response) {
                if (content == null || call != profileRequest) return;
                if (response.code() == 401) {
                    session.clearInvalidVinmarkSession(token);
                    load();
                } else if (response.isSuccessful() && response.body() != null) {
                    render(response.body());
                } else showError(response.code(), null);
            }
            @Override public void onFailure(Call<User> call, Throwable error) {
                if (content != null && call == profileRequest && !call.isCanceled()) showError(0, error);
            }
        });
    }

    private void showError(int status, Throwable error) {
        content.removeAllViews();
        String message = com.project.network.VinmarkRead.connectionMessage(requireContext(), status, error);
        row(group(message + " Phiên đăng nhập vẫn được giữ."), R.drawable.ic_vinmark_account, "Thử lại", this::load);
        support(null);
    }

    private void render(User user) {
        content.removeAllViews();
        LinearLayout profile = group(null);
        LinearLayout item = line();
        item.setPadding(dp(12), dp(12), dp(12), dp(12));
        FrameLayout avatar = new FrameLayout(requireContext());
        android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(VinmarkUi.LEAF);
        avatar.setBackground(circle);
        avatar.setClipToOutline(true);
        String name = user.getName() == null ? "" : user.getName().trim();
        TextView initial = label(name.isEmpty() ? "V" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT), 20, GREEN, true);
        initial.setGravity(Gravity.CENTER);
        avatar.addView(initial, new FrameLayout.LayoutParams(-1, -1));
        if (user.getAvatar() != null && user.getAvatar().getUrl() != null) {
            ImageView photo = new ImageView(requireContext());
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            avatar.addView(photo, new FrameLayout.LayoutParams(-1, -1));
            Glide.with(this).load(user.getAvatar().getUrl()).circleCrop().into(photo);
        }
        item.addView(avatar, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout info = column();
        info.setPadding(dp(12), 0, dp(8), 0);
        info.addView(label(name.isEmpty() ? "Tài khoản Vinmark" : name, 17, INK, true));
        String contact = android.text.TextUtils.isEmpty(user.getPhone()) ? user.getEmail() : user.getPhone();
        if (!android.text.TextUtils.isEmpty(contact)) info.addView(label(contact, 14, MUTED, false));
        item.addView(info, new LinearLayout.LayoutParams(0, -2, 1));
        arrow(item);
        profile.addView(item);
        item.setContentDescription("Thông tin cá nhân, " + name);
        item.setOnClickListener(v -> navigate(R.id.navigation_edit_profile));

        LinearLayout account = group("Tài khoản của tôi");
        row(account, R.drawable.ic_vinmark_pin, "Địa chỉ giao hàng", () ->
                startActivity(new Intent(requireContext(), VinmarkAddressesActivity.class)));
        row(account, R.drawable.ic_notifications, "Thông báo", () ->
                startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, requireContext().getPackageName())));
        row(account, R.drawable.ic_lock, "Cài đặt", () -> navigate(R.id.navigation_settings));
        row(account, R.drawable.ic_vinmark_heart, "Sản phẩm yêu thích", () -> navigate(R.id.navigation_wishlist));
        row(account, R.drawable.ic_rate_review, "Đánh giá", () ->
                startActivity(new Intent(requireContext(), com.project.muse_android.search.MyReviewsActivity.class)));
        support(user);
        row(group(null), R.drawable.ic_logout_new, "Đăng xuất", () -> {
            LogoutDialog dialog = new LogoutDialog();
            dialog.setOnLogoutListener(() -> {
                session.clearSession();
                load();
            });
            dialog.show(getParentFragmentManager(), "vinmark_logout");
        });
    }

    private void support(User user) {
        row(group("Hỗ trợ"), R.drawable.ic_email, "Liên hệ hỗ trợ", () -> {
            Intent form = new Intent(requireContext(), VinmarkSupportActivity.class);
            form.putExtra("name", user == null ? session.getUserName() : user.getName());
            form.putExtra("email", user == null ? session.getUserEmail() : user.getEmail());
            if (user != null) form.putExtra("phone", user.getPhone());
            startActivity(form);
        });
    }
    private LinearLayout group(String title) {
        LinearLayout card = column();
        android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable();
        surface.setColor(0xffffffff);
        surface.setCornerRadius(dp(12));
        surface.setStroke(dp(1), VinmarkUi.LINE);
        card.setBackground(surface);
        card.setClipToOutline(true);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(10);
        content.addView(card, params);
        if (title != null) {
            TextView heading = label(title, 16, INK, true);
            heading.setPadding(dp(14), dp(12), dp(14), dp(10));
            card.addView(heading);
        }
        return card;
    }

    private void row(LinearLayout parent, int icon, String title, Runnable action) {
        if (parent.getChildCount() > 0) {
            View divider = new View(requireContext());
            divider.setBackgroundColor(VinmarkUi.LINE);
            parent.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        }
        LinearLayout item = line();
        item.setMinimumHeight(dp(54));
        item.setPadding(dp(14), dp(10), dp(12), dp(10));
        ImageView image = new ImageView(requireContext());
        image.setImageResource(icon);
        image.setColorFilter(GREEN);
        item.addView(image, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView text = label(title, 16, INK, false);
        text.setPadding(dp(12), 0, dp(8), 0);
        item.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        arrow(item);
        item.setOnClickListener(v -> action.run());
        parent.addView(item);
    }

    private void arrow(LinearLayout row) {
        ImageView arrow = new ImageView(requireContext());
        arrow.setImageResource(R.drawable.ic_vinmark_chevron);
        arrow.setRotation(-90);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(20), dp(20)));
    }

    private void navigate(int route) {
        NavHostFragment.findNavController(this).navigate(route);
    }

    private LinearLayout line() {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(requireContext());
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView text = new TextView(requireContext());
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        return text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override public void onDestroyView() {
        if (profileRequest != null) profileRequest.cancel();
        content = null;
        super.onDestroyView();
    }
}

