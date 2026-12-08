package com.project.muse_android.order;

import android.Manifest;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.gson.JsonParser;
import com.google.zxing.WriterException;
import com.project.models.VinmarkPayment;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.auth.AuthActivity;
import com.project.network.HomeApiClient;
import com.project.network.VinmarkRead;
import com.project.utils.SessionManager;

import java.io.IOException;
import java.util.Locale;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class VinmarkPaymentActivity extends AppCompatActivity {
    private static final String ORDER_ID = "vinmark_payment_order";
    private static final String RETURN_TO_DETAIL = "return_to_detail";
    private static final int MAX_POLLS = 60;
    private static final long FIRST_POLL_INTERVAL_MS = 5000;
    private static final long LATER_POLL_INTERVAL_MS = 20000;
    private static final int TINT = VinmarkUi.LEAF;
    private static final int WARNING = 0xff795000;
    private static final int WARNING_SURFACE = 0xfffff3d8;
    private static final int ERROR = 0xff952b2f;
    private static final int ERROR_SURFACE = 0xffffeef0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable poll = this::checkPayment;
    private final Runnable tick = this::updateCountdown;
    private VinmarkOrderUi ui;
    private ScrollView scroll;
    private LinearLayout content;
    private TextView banner;
    private TextView countdown;
    private TextView saveButton;
    private TextView checkButton;
    private String orderId;
    private VinmarkPayment payment;
    private Call<VinmarkPayment> request;
    private int remainingPolls;
    private long expiresAtElapsed;
    private boolean foreground;
    private boolean renewing;
    private boolean saving;
    private boolean locallyExpired;
    private boolean detailsExpanded;
    private Bitmap qr;
    private String qrData;
    private final ActivityResultLauncher<String> storagePermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) saveQr();
                else toast("Hãy cấp quyền lưu ảnh hoặc sao chép thông tin chuyển khoản.");
            });

    public static Intent intent(Context context, String orderId) {
        return new Intent(context, VinmarkPaymentActivity.class).putExtra(ORDER_ID, orderId);
    }

    static Intent intentFromOrderDetail(Context context, String orderId) {
        return intent(context, orderId).putExtra(RETURN_TO_DETAIL, true);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        orderId = getIntent().getStringExtra(ORDER_ID);
        if (orderId == null || !orderId.matches("[0-9]+")) {
            finish();
            return;
        }
        detailsExpanded = state != null && state.getBoolean("detailsExpanded");
        ui = new VinmarkOrderUi(this);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(false);

        LinearLayout root = ui.column();
        root.setBackgroundColor(VinmarkOrderUi.PAGE);
        LinearLayout header = VinmarkUi.toolbar(this, "Chuyển khoản ngân hàng", this::finish);
        VinmarkUi.greenToolbar(header);
        root.addView(header);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = ui.column();
        content.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            header.setPadding(0, bars.top, 0, 0);
            root.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
        setContentView(root);
        showLoading("Đang tải mã QR…");
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("detailsExpanded", detailsExpanded);
    }

    @Override protected void onResume() {
        super.onResume();
        if (content == null) return;
        foreground = true;
        restartChecks();
        updateCountdown();
    }

    @Override protected void onPause() {
        foreground = false;
        handler.removeCallbacks(poll);
        handler.removeCallbacks(tick);
        if (request != null && !renewing) {
            request.cancel();
            request = null;
        }
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (request != null) request.cancel();
        request = null;
        super.onDestroy();
    }

    private void restartChecks() {
        remainingPolls = MAX_POLLS;
        checkPayment();
    }

    private void checkPayment() {
        if (!foreground || request != null) return;
        handler.removeCallbacks(poll);
        SessionManager session = new SessionManager(this);
        String token = session.getVinmarkToken();
        if (token == null) {
            askForLogin();
            return;
        }
        request = HomeApiClient.getCatalogApiService().getOrderPayment("Bearer " + token, orderId);
        request.timeout().timeout(12, java.util.concurrent.TimeUnit.SECONDS);
        if (checkButton != null) checkButton.setEnabled(false);
        remainingPolls--;
        enqueue(session, token);
    }

    private void renewPayment() {
        if (!foreground || renewing) return;
        if (request != null) request.cancel();
        handler.removeCallbacks(poll);
        SessionManager session = new SessionManager(this);
        String token = session.getVinmarkToken();
        if (token == null) {
            request = null;
            askForLogin();
            return;
        }
        renewing = true;
        showLoading("Đang tạo mã QR mới…");
        request = HomeApiClient.getCatalogApiService().renewOrderPayment("Bearer " + token, orderId);
        enqueue(session, token);
    }

    private void enqueue(SessionManager session, String token) {
        request.enqueue(new Callback<VinmarkPayment>() {
            @Override public void onResponse(Call<VinmarkPayment> call, Response<VinmarkPayment> response) {
                if (call != request || isDestroyed() || isFinishing()) {
                    if (response.errorBody() != null) response.errorBody().close();
                    return;
                }
                boolean wasRenewal = renewing;
                request = null;
                renewing = false;
                if (checkButton != null) checkButton.setEnabled(true);
                if (response.code() == 401) session.clearInvalidVinmarkSession(token);
                if (!token.equals(session.getVinmarkToken())) {
                    if (response.errorBody() != null) response.errorBody().close();
                    clearPayment();
                    showLoading("Đang tải mã QR…");
                    if (foreground) restartChecks();
                    return;
                }
                VinmarkPayment result = response.body();
                if (response.isSuccessful() && result != null && orderId.equals(result.id)
                        && "payos".equals(result.paymentMethod) && result.totalPrice != null) {
                    applyPayment(result, wasRenewal);
                    if (wasRenewal && !isTerminal()) restartChecks();
                    else scheduleCheck();
                } else if (response.code() == 404) {
                    if (response.errorBody() != null) response.errorBody().close();
                    clearPayment();
                    showMessage("Chưa mở được thanh toán", "Kiểm tra đơn hàng rồi thử lại.", VinmarkPaymentActivity.this::restartChecks);
                } else {
                    failure(readError(response), wasRenewal);
                }
            }

            @Override public void onFailure(Call<VinmarkPayment> call, Throwable error) {
                if (call != request || isDestroyed() || isFinishing()) return;
                boolean wasRenewal = renewing;
                renewing = false;
                request = null;
                if (checkButton != null) checkButton.setEnabled(true);
                failure(VinmarkRead.connectionMessage(VinmarkPaymentActivity.this, 0, error), wasRenewal);
            }
        });
    }

    private String readError(Response<?> response) {
        try (okhttp3.ResponseBody error = response.errorBody()) {
            if (error != null && (response.code() == 422 || response.code() == 502)) {
                return JsonParser.parseString(error.string()).getAsJsonObject().get("message").getAsString();
            }
        } catch (Exception ignored) {
            // Fall back to the connection status for non-JSON errors.
        }
        return VinmarkRead.connectionMessage(this, response.code(), null);
    }

    private void failure(String reason, boolean wasRenewal) {
        if (payment == null) {
            showMessage("Chưa kiểm tra được thanh toán", reason, this::restartChecks);
        } else {
            if (wasRenewal) render(false);
            setBanner(reason);
            updateCountdown();
        }
        scheduleCheck();
    }

    private void askForLogin() {
        clearPayment();
        showMessage("Đăng nhập Vinmark", "Đăng nhập bằng tài khoản đã đặt đơn để tiếp tục.", null);
        content.addView(ui.action("Đăng nhập", () -> startActivity(
                new Intent(this, AuthActivity.class).putExtra("from_checkout", true))));
    }

    private void scheduleCheck() {
        if (!foreground || isTerminal()) return;
        handler.removeCallbacks(poll);
        if (remainingPolls > 0) {
            long delay = remainingPolls > MAX_POLLS - 12 ? FIRST_POLL_INTERVAL_MS : LATER_POLL_INTERVAL_MS;
            handler.postDelayed(poll, delay);
        } else {
            setBanner("Đã tạm dừng tự kiểm tra. Bấm Kiểm tra trạng thái để cập nhật.");
        }
    }

    private boolean isTerminal() {
        if (payment == null) return false;
        String status = payment.paymentStatus;
        return "completed".equals(status) || "cancelled".equals(status) || "failed".equals(status);
    }

    private void applyPayment(VinmarkPayment next, boolean forceRender) {
        boolean animateSuccess = "completed".equals(next.paymentStatus)
                && (payment == null || !"completed".equals(payment.paymentStatus));
        long now = SystemClock.elapsedRealtime();
        boolean sameTransfer = payment != null && sameTransfer(payment.transfer, next.transfer);
        long deadline = next.transfer == null || next.transfer.expiresAt <= 0 || next.serverTime <= 0 ? 0
                : now + Math.max(0, next.transfer.expiresAt - next.serverTime) * 1000;
        if (sameTransfer && expiresAtElapsed != 0 && deadline != 0) deadline = Math.min(expiresAtElapsed, deadline);
        boolean expired = deadline != 0 && deadline <= now;
        boolean changed = forceRender || payment == null || !Objects.equals(payment.paymentStatus, next.paymentStatus)
                || payment.canRenew != next.canRenew || !Objects.equals(payment.totalPrice, next.totalPrice)
                || !sameTransfer || locallyExpired != expired;
        expiresAtElapsed = deadline;
        payment = next;
        locallyExpired = expired;
        if (changed) render(animateSuccess);
        setBanner(null);
        updateCountdown();
    }

    private static boolean sameTransfer(VinmarkPayment.Transfer before, VinmarkPayment.Transfer after) {
        if (before == null || after == null) return before == after;
        return before.expiresAt == after.expiresAt
                && Objects.equals(before.qrCode, after.qrCode)
                && Objects.equals(before.bankCode, after.bankCode)
                && Objects.equals(before.accountName, after.accountName)
                && Objects.equals(before.accountNumber, after.accountNumber)
                && Objects.equals(before.description, after.description);
    }

    private void clearPayment() {
        payment = null;
        expiresAtElapsed = 0;
        locallyExpired = false;
        qr = null;
        qrData = null;
    }

    private void render(boolean animateSuccess) {
        resetContent();
        String status = payment.paymentStatus;
        boolean expired = "expired".equals(status) || locallyExpired;
        if ("completed".equals(status)) {
            renderSuccess(animateSuccess);
            return;
        }

        LinearLayout overview = ui.card(content);
        overview.setGravity(Gravity.CENTER_HORIZONTAL);
        overview.addView(centered("Đơn #" + orderId, 13, VinmarkOrderUi.MUTED, true));
        overview.addView(centered("Số tiền cần chuyển", 14, VinmarkOrderUi.MUTED, false));
        TextView amount = centered(VinmarkOrderUi.money(payment.totalPrice), 30, VinmarkOrderUi.INK, true);
        ViewCompat.setAccessibilityHeading(amount, true);
        overview.addView(amount);

        if (isTerminal()) {
            addStateBadge(overview, "cancelled".equals(status) ? "Thanh toán đã hủy" : "Thanh toán thất bại",
                    ERROR, ERROR_SURFACE);
            content.addView(ui.action("Xem đơn hàng", this::viewOrder));
            return;
        }

        boolean pending = "pending".equals(status);
        VinmarkPayment.Transfer transfer = pending && !expired ? payment.transfer : null;
        addStateBadge(overview, expired ? "Mã QR đã hết hạn" : pending && transfer != null
                ? "Đang chờ chuyển khoản" : "Chưa có mã QR", WARNING, WARNING_SURFACE);

        if (transfer != null) {
            addTransferCard(overview, transfer);
            addTransferDetails(transfer);
        } else if (expired) {
            addNote(overview, payment.canRenew ? "Tạo mã mới để tiếp tục thanh toán cho đơn này."
                    : "Hãy kiểm tra trạng thái giao dịch trước khi chuyển khoản.");
        } else {
            addNote(overview, "Bạn có thể mở lại thanh toán từ chi tiết đơn hàng.");
        }

        if (payment.canRenew) content.addView(ui.action("Tạo mã QR mới", this::renewPayment));
        banner = ui.label("", 14, WARNING, false);
        banner.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        banner.setBackground(ui.background(WARNING_SURFACE, 10, false));
        banner.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        banner.setVisibility(View.GONE);
        content.addView(banner);
        checkButton = secondaryAction("Kiểm tra trạng thái", this::restartChecks);
        checkButton.setEnabled(request == null);
        content.addView(checkButton);
    }

    private void addTransferCard(LinearLayout overview, VinmarkPayment.Transfer transfer) {
        if (!Objects.equals(qrData, transfer.qrCode)) {
            qrData = transfer.qrCode;
            try {
                qr = VinmarkQrImage.encode(qrData);
            } catch (WriterException error) {
                qr = null;
            }
        }
        if (qr != null) {
            ImageView image = new ImageView(this);
            image.setImageBitmap(qr);
            image.setBackgroundColor(Color.WHITE);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("Mã QR chuyển khoản cho đơn " + orderId);
            LinearLayout.LayoutParams qrParams = new LinearLayout.LayoutParams(-1, ui.dp(224));
            qrParams.topMargin = ui.dp(4);
            overview.addView(image, qrParams);
        } else {
            addNote(overview, "Chưa hiển thị được ảnh QR. Bạn có thể dùng thông tin chuyển khoản bên dưới.");
        }
        if (expiresAtElapsed > 0) {
            countdown = centered("", 14, VinmarkOrderUi.MUTED, true);
            countdown.setFontFeatureSettings("tnum");
            overview.addView(countdown);
        }
        if (qr != null) {
            saveButton = secondaryAction("Tải ảnh QR", this::saveQr);
            saveButton.setEnabled(!saving);
            LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(-2, -2);
            saveParams.topMargin = ui.dp(4);
            overview.addView(saveButton, saveParams);
        }
    }

    private void addTransferDetails(VinmarkPayment.Transfer transfer) {
        LinearLayout card = ui.card(content);
        card.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        if (qr == null) detailsExpanded = true;
        LinearLayout fields = ui.column();
        TextView heading = ui.label("Thông tin chuyển khoản", 15, VinmarkOrderUi.INK, true);
        heading.setMinHeight(ui.dp(48));
        heading.setTextColor(VinmarkOrderUi.INK);
        heading.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        heading.setPadding(0, ui.dp(8), ui.dp(8), ui.dp(8));
        heading.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_vinmark_chevron, 0);
        heading.setCompoundDrawableTintList(ColorStateList.valueOf(ui.green));
        heading.setCompoundDrawablePadding(ui.dp(8));
        heading.setFocusable(true);
        heading.setOnClickListener(v -> {
            detailsExpanded = !detailsExpanded;
            updateDetailsVisibility(heading, fields);
        });
        card.addView(heading);
        fields.setPadding(0, 0, 0, ui.dp(10));
        addField(fields, "Mã ngân hàng", transfer.bankCode, false);
        addField(fields, "Tên người nhận", transfer.accountName, false);
        addField(fields, "Số tài khoản", transfer.accountNumber, true);
        addField(fields, "Nội dung chuyển khoản", transfer.description, true);
        card.addView(fields);
        updateDetailsVisibility(heading, fields);
    }

    private void updateDetailsVisibility(TextView heading, LinearLayout fields) {
        fields.setVisibility(detailsExpanded ? View.VISIBLE : View.GONE);
        if (Build.VERSION.SDK_INT >= 30) {
            heading.setStateDescription(detailsExpanded ? "Đang mở" : "Đang thu gọn");
        }
    }

    private void addField(LinearLayout fields, String name, String value, boolean copy) {
        if (value == null || value.isEmpty()) return;
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, ui.dp(4), 0, ui.dp(4));
        fields.addView(row);
        LinearLayout text = ui.column();
        text.addView(ui.label(name, 13, VinmarkOrderUi.MUTED, false));
        TextView field = ui.label(value, 15, VinmarkOrderUi.INK, true);
        field.setTextIsSelectable(true);
        text.addView(field);
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        if (copy) {
            String fieldName = name.toLowerCase(Locale.ROOT);
            TextView button = secondaryAction("Sao chép", () -> {
                ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText(name, value));
                    toast("Đã sao chép " + fieldName + ".");
                }
            });
            button.setContentDescription("Sao chép " + fieldName);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.setMarginStart(ui.dp(8));
            row.addView(button, params);
        }
    }

    private void renderSuccess(boolean animate) {
        LinearLayout card = ui.card(content);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(ui.dp(16), ui.dp(24), ui.dp(16), ui.dp(20));
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_check_circle);
        mark.setImageTintList(ColorStateList.valueOf(ui.green));
        mark.setBackground(ui.background(TINT, 36, false));
        mark.setPadding(ui.dp(14), ui.dp(14), ui.dp(14), ui.dp(14));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(mark, new LinearLayout.LayoutParams(ui.dp(64), ui.dp(64)));
        TextView title = centered("Thanh toán thành công", 22, ui.green, true);
        title.setPadding(0, ui.dp(12), 0, ui.dp(4));
        ViewCompat.setAccessibilityHeading(title, true);
        card.addView(title);
        card.addView(centered(VinmarkOrderUi.money(payment.totalPrice), 30, VinmarkOrderUi.INK, true));
        card.addView(centered("Đơn #" + orderId, 14, VinmarkOrderUi.MUTED, true));
        content.addView(ui.action("Xem đơn hàng", this::viewOrder));
        scroll.scrollTo(0, 0);
        if (animate && foreground) {
            title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            mark.setScaleX(0.85f);
            mark.setScaleY(0.85f);
            mark.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
        }
    }

    private void viewOrder() {
        if (!getIntent().getBooleanExtra(RETURN_TO_DETAIL, false)) {
            startActivity(new Intent(this, VinmarkOrderDetailActivity.class)
                    .putExtra(VinmarkOrderDetailActivity.ORDER_ID, orderId));
        }
        finish();
    }

    private void addStateBadge(LinearLayout parent, String title, int color, int surface) {
        TextView badge = centered(title, 13, color, true);
        badge.setPadding(ui.dp(10), ui.dp(5), ui.dp(10), ui.dp(5));
        badge.setBackground(ui.background(surface, 16, false));
        badge.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.topMargin = ui.dp(4);
        parent.addView(badge, params);
    }

    private void addNote(LinearLayout parent, String text) {
        TextView note = centered(text, 14, VinmarkOrderUi.MUTED, false);
        note.setPadding(0, ui.dp(8), 0, ui.dp(4));
        parent.addView(note);
    }

    private TextView centered(String title, int size, int color, boolean bold) {
        TextView view = ui.label(title, size, color, bold);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private TextView secondaryAction(String label, Runnable click) {
        TextView button = VinmarkUi.button(this, label, false, click);
        button.setTextColor(ui.green);
        button.setPadding(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(6));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18476900),
                ui.background(TINT, 10, false), null));
        button.setFocusable(true);
        return button;
    }

    private void updateCountdown() {
        handler.removeCallbacks(tick);
        if (!foreground || expiresAtElapsed == 0 || payment == null || payment.transfer == null || locallyExpired || renewing) return;
        long left = Math.max(0, (expiresAtElapsed - SystemClock.elapsedRealtime() + 999) / 1000);
        if (left == 0) {
            locallyExpired = true;
            render(false);
            checkPayment();
            return;
        }
        if (countdown != null) {
            countdown.setText(String.format(Locale.ROOT, "Hết hạn sau %02d:%02d", left / 60, left % 60));
        }
        handler.postDelayed(tick, 1000);
    }

    private void saveQr() {
        if (qr == null || saving || locallyExpired || renewing || payment == null || payment.transfer == null
                || !"pending".equals(payment.paymentStatus)) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        Bitmap image = qr;
        Context appContext = getApplicationContext();
        saving = true;
        if (saveButton != null) saveButton.setEnabled(false);
        new Thread(() -> {
            String result;
            try {
                VinmarkQrImage.save(appContext, image, orderId);
                result = "Đã lưu ảnh QR vào thư viện, trong thư mục Vinmark.";
            } catch (IOException | RuntimeException error) {
                result = "Chưa lưu được ảnh QR. Hãy thử lại.";
            }
            String message = result;
            runOnUiThread(() -> {
                saving = false;
                if (isDestroyed() || isFinishing()) return;
                if (saveButton != null) saveButton.setEnabled(true);
                toast(message);
            });
        }, "VinmarkQrSave").start();
    }

    private void showMessage(String title, String text, Runnable retry) {
        resetContent();
        LinearLayout card = ui.card(content);
        card.addView(ui.label(title, 19, VinmarkOrderUi.INK, true));
        if (text != null) card.addView(ui.label(text, 14, VinmarkOrderUi.MUTED, false));
        if (retry != null) content.addView(ui.action("Thử lại", retry));
    }

    private void showLoading(String title) {
        resetContent();
        LinearLayout loading = ui.card(content);
        loading.setGravity(Gravity.CENTER_HORIZONTAL);
        loading.addView(centered("Đơn #" + orderId, 13, VinmarkOrderUi.MUTED, true));
        if (payment != null) loading.addView(centered(VinmarkOrderUi.money(payment.totalPrice), 30,
                VinmarkOrderUi.INK, true));
        TextView status = centered(title, 17, VinmarkOrderUi.INK, true);
        status.setPadding(0, ui.dp(8), 0, ui.dp(8));
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        loading.addView(status);
        android.widget.FrameLayout placeholder = new android.widget.FrameLayout(this);
        placeholder.setBackground(ui.background(VinmarkOrderUi.PAGE, 12, false));
        ProgressBar progress = new ProgressBar(this);
        progress.setIndeterminateTintList(ColorStateList.valueOf(ui.green));
        placeholder.addView(progress, new android.widget.FrameLayout.LayoutParams(ui.dp(30), ui.dp(30), Gravity.CENTER));
        loading.addView(placeholder, new LinearLayout.LayoutParams(-1, ui.dp(180)));
        scroll.scrollTo(0, 0);
    }

    private void resetContent() {
        content.removeAllViews();
        countdown = null;
        banner = null;
        saveButton = null;
        checkButton = null;
    }

    private void setBanner(String message) {
        if (banner == null) return;
        banner.setText(message);
        banner.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
