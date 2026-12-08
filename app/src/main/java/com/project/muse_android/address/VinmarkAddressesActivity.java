package com.project.muse_android.address;

import com.project.muse_android.ui.VinmarkUi;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.project.models.VinmarkAddress;
import com.project.muse_android.auth.AuthActivity;
import com.project.network.CatalogApiService;
import com.project.network.HomeApiClient;
import com.project.utils.SessionManager;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VinmarkAddressesActivity extends AppCompatActivity {
    public static final String SELECT_FOR_CART = "select_for_cart";
    private LinearLayout content;
    private LinearLayout footer;
    private TextView screenTitle;
    private ScrollView scroll;
    private boolean editing;
    private JsonObject recentlyAdded;
    private long selectedId = -1;
    private boolean selecting;
    private SessionManager session;
    private boolean busy;
    private boolean awaitingLogin;
    private final CatalogApiService api = HomeApiClient.getCatalogApiService();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        session = new SessionManager(this);
        selecting = getIntent().getBooleanExtra(SELECT_FOR_CART, false);
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(android.graphics.Color.TRANSPARENT);
        androidx.core.view.WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(VinmarkUi.PAPER);
        LinearLayout header = VinmarkUi.toolbar(this, "Địa chỉ giao hàng", () -> {
            if (!busy) closeScreen();
        });
        screenTitle = (TextView) header.getChildAt(1);
        root.addView(header);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(12), dp(12), dp(12));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setBackgroundColor(0xffffffff);
        footer.setPadding(dp(12), 0, dp(12), 0);
        footer.setVisibility(View.GONE);
        root.addView(footer);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            header.setPadding(0, bars.top, 0, 0);
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(root);
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { if (!busy) closeScreen(); }
        });
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (awaitingLogin) {
            awaitingLogin = false;
            load();
        }
    }

    private String authorization() {
        return "Bearer " + session.getVinmarkToken();
    }

    private void load() {
        header();
        if (session.getVinmarkToken() == null) {
            label(content, "Đăng nhập Vinmark để quản lý địa chỉ.", 16);
            button(content, "Đăng nhập", () -> {
                awaitingLogin = true;
                startActivity(new Intent(this, AuthActivity.class).putExtra("from_checkout", true));
            });
            return;
        }
        label(content, "Đang tải địa chỉ…", 16);
        api.getAddresses(authorization()).enqueue(new Callback<List<VinmarkAddress>>() {
            @Override
            public void onResponse(Call<List<VinmarkAddress>> call, Response<List<VinmarkAddress>> response) {
                if (isFinishing() || isDestroyed()) return;
                if (response.code() == 401) {
                    session.clearSession();
                    load();
                } else if (response.isSuccessful() && response.body() != null) {
                    render(response.body());
                } else {
                    showError();
                }
            }

            @Override
            public void onFailure(Call<List<VinmarkAddress>> call, Throwable error) {
                if (!isFinishing() && !isDestroyed()) showError();
            }
        });
    }

    private void header() {
        editing = false;
        screenTitle.setText("Địa chỉ giao hàng");
        content.removeAllViews();
        footer.removeAllViews();
        footer.setVisibility(View.GONE);
    }

    private void showError() {
        header();
        label(content, "Không tải được sổ địa chỉ.", 16);
        button(content, "Thử lại", this::load);
    }

    private void render(List<VinmarkAddress> addresses) {
        header();
        if (selecting && recentlyAdded != null) {
            JsonObject added = recentlyAdded;
            recentlyAdded = null;
            selectedId = addresses.stream().filter(address ->
                    java.util.Objects.equals(address.fullName, added.get("full_name").getAsString())
                            && java.util.Objects.equals(address.phone, added.get("phone").getAsString())
                            && java.util.Objects.equals(address.address, added.get("address").getAsString())
                            && java.util.Objects.equals(address.city, added.get("city").getAsString()))
                    .mapToLong(address -> address.id).max().orElse(-1);
        }
        if (selecting && addresses.stream().noneMatch(address -> address.id == selectedId)) {
            selectedId = addresses.stream().filter(address -> address.primary)
                    .mapToLong(address -> address.id).findFirst().orElse(-1);
        }
        if (addresses.isEmpty()) label(content, "Bạn chưa có địa chỉ giao hàng.", 16);
        for (VinmarkAddress address : addresses) {
            com.google.android.material.card.MaterialCardView card = new com.google.android.material.card.MaterialCardView(this);
            card.setCardBackgroundColor(0xffffffff);
            card.setCardElevation(0);
            card.setRadius(dp(12));
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(VinmarkUi.LINE);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.topMargin = dp(12);
            content.addView(card, params);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(16), dp(12), dp(16), dp(8));
            card.addView(row);
            label(row, address.fullName, 17);
            if (address.primary) {
                TextView badge = new TextView(this);
                badge.setText("Mặc định");
                badge.setTextColor(VinmarkUi.FOREST);
                badge.setTextSize(12);
                badge.setBackgroundResource(com.project.muse_android.R.drawable.bg_default_address_badge);
                badge.setPadding(dp(8), dp(3), dp(8), dp(3));
                row.addView(badge, new LinearLayout.LayoutParams(-2, -2));
            }
            label(row, address.phone, 15);
            label(row, address.location(), 15);
            if (selecting) {
                android.widget.RadioButton choice = new android.widget.RadioButton(this);
                choice.setText("Chọn địa chỉ này");
                choice.setTextColor(VinmarkUi.INK);
                choice.setButtonTintList(android.content.res.ColorStateList.valueOf(VinmarkUi.FOREST));
                choice.setChecked(address.id == selectedId);
                choice.setOnClickListener(view -> {
                    if (busy) return;
                    selectedId = address.id;
                    render(addresses);
                });
                row.addView(choice);
            }
            LinearLayout actions = new LinearLayout(this);
            actions.setGravity(android.view.Gravity.END);
            row.addView(actions);
            action(actions, "Sửa", VinmarkUi.FOREST, () -> editAddress(address));
            if (!selecting && !address.primary) {
                action(actions, "Đặt mặc định", VinmarkUi.FOREST,
                        () -> mutate(api.setDefaultAddress(authorization(), address.id), null));
            }
            MaterialButton delete = action(actions, "Xóa", VinmarkUi.ERROR, () -> {
                AlertDialog confirm = new MaterialAlertDialogBuilder(this)
                        .setTitle("Xóa địa chỉ này?")
                        .setMessage(address.location())
                        .setNegativeButton("Hủy", null)
                        .setPositiveButton("Xóa địa chỉ", (dialog, which) ->
                                mutate(api.deleteAddress(authorization(), address.id), null))
                        .create();
                confirm.show();
                confirm.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(VinmarkUi.ERROR);
            });
            delete.setIconResource(com.project.muse_android.R.drawable.ic_vinmark_trash);
            delete.setIconTint(android.content.res.ColorStateList.valueOf(VinmarkUi.ERROR));
            delete.setIconSize(dp(20));
        }
        button(content, "+ Thêm địa chỉ", this::add);
        if (selecting && selectedId > 0) {
            footer.setVisibility(View.VISIBLE);
            button(footer, "Xác nhận", () -> {
                boolean alreadyDefault = addresses.stream().anyMatch(address -> address.id == selectedId && address.primary);
                if (alreadyDefault) finish();
                else mutate(api.setDefaultAddress(authorization(), selectedId), null, true);
            });
        }
    }

    private void closeScreen() {
        if (editing) {
            ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(content.getWindowToken(), 0);
            load();
        } else {
            finish();
        }
    }

    private void add() {
        editAddress(null);
    }

    private void editAddress(VinmarkAddress existing) {
        header();
        editing = true;
        screenTitle.setText(existing == null ? "Thêm địa chỉ giao hàng" : "Sửa địa chỉ giao hàng");
        scroll.scrollTo(0, 0);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setBackgroundResource(com.project.muse_android.R.drawable.bg_vinmark_logout);
        form.setPadding(dp(16), dp(12), dp(16), dp(12));
        content.addView(form);
        EditText name = field(form, "Họ tên người nhận", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setText(session.getUserName());
        EditText phone = field(form, "Số điện thoại", InputType.TYPE_CLASS_PHONE);
        EditText city = field(form, "Tỉnh/Thành phố", InputType.TYPE_CLASS_TEXT);
        EditText ward = field(form, "Phường/Xã", InputType.TYPE_CLASS_TEXT);
        EditText street = field(form, "Địa chỉ chi tiết", InputType.TYPE_CLASS_TEXT);
        CheckBox primary = new CheckBox(this);
        primary.setText("Đặt làm địa chỉ mặc định");
        primary.setTextColor(VinmarkUi.INK);
        primary.setButtonTintList(android.content.res.ColorStateList.valueOf(VinmarkUi.FOREST));
        if (existing != null) {
            name.setText(existing.fullName);
            phone.setText(existing.phone);
            city.setText(existing.city);
            street.setText(existing.address);
            ward.setVisibility(View.GONE);
            primary.setChecked(existing.primary);
            primary.setEnabled(!existing.primary);
        }
        form.addView(primary);
        TextView error = new TextView(this);
        error.setTextColor(VinmarkUi.ERROR);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(error);
        int saveId = View.generateViewId();
        button(form, "Lưu địa chỉ", () -> {
            error.setText("");
            boolean valid = true;
            for (EditText input : new EditText[]{name, phone, city, street}) {
                if (input.getText().toString().trim().isEmpty()) {
                    input.setError("Vui lòng nhập thông tin này");
                    valid = false;
                }
            }
            if (!phone.getText().toString().trim().matches("[0-9]{10}")) {
                phone.setError("Số điện thoại phải có 10 chữ số");
                valid = false;
            }
            if (!valid) return;
            String address = street.getText().toString().trim();
            String wardName = ward.getText().toString().trim();
            JsonObject data = new JsonObject();
            data.addProperty("full_name", name.getText().toString().trim());
            data.addProperty("phone", phone.getText().toString().trim());
            data.addProperty("address", wardName.isEmpty() ? address : address + ", " + wardName);
            data.addProperty("city", city.getText().toString().trim());
            data.addProperty("default", primary.isChecked());
            MaterialButton save = form.findViewById(saveId);
            save.setEnabled(false);
            busy = true;
            Call<JsonObject> saveRequest = existing == null ? api.addAddress(authorization(), data)
                    : api.editAddress(authorization(), existing.id, data);
            saveRequest.enqueue(new Callback<JsonObject>() {
                @Override
                public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                    busy = false;
                    if (isFinishing() || isDestroyed()) return;
                    save.setEnabled(true);
                    if (response.isSuccessful()) {
                        if (selecting && existing == null) recentlyAdded = data;
                        closeScreen();
                    } else if (response.code() == 401) {
                        session.clearSession();
                        closeScreen();
                    } else {
                        error.setText(errorMessage(response));
                    }
                }

                @Override
                public void onFailure(Call<JsonObject> call, Throwable failure) {
                    busy = false;
                    if (isFinishing() || isDestroyed()) return;
                    save.setEnabled(true);
                    error.setText("Không kết nối được với Vinmark. Hãy thử lại.");
                }
            });
        }).setId(saveId);
    }

    private String errorMessage(Response<?> response) {
        if (response.code() == 422 && response.errorBody() != null) {
            try (okhttp3.ResponseBody body = response.errorBody()) {
                return JsonParser.parseString(body.string()).getAsJsonObject().get("message").getAsString();
            } catch (Exception ignored) {
                // Keep the fallback for a response without validation details.
            }
        }
        return "Không lưu được địa chỉ. Hãy kiểm tra dữ liệu rồi thử lại.";
    }

    private MaterialButton action(LinearLayout parent, String text, int color, Runnable callback) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextColor(color);
        button.setMinHeight(dp(44));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0x00000000));
        button.setOnClickListener(view -> { if (!busy) callback.run(); });
        parent.addView(button, new LinearLayout.LayoutParams(-2, -2));
        return button;
    }

    private void mutate(Call<JsonObject> call, AlertDialog dialog) {
        mutate(call, dialog, false);
    }

    private void mutate(Call<JsonObject> call, AlertDialog dialog, boolean finishOnSuccess) {
        if (busy) return;
        busy = true;
        call.enqueue(new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                busy = false;
                if (isFinishing() || isDestroyed()) return;
                if (response.isSuccessful() || response.code() == 401) {
                    if (dialog != null) dialog.dismiss();
                    if (response.code() == 401) session.clearSession();
                    if (response.isSuccessful() && finishOnSuccess) finish();
                    else load();
                } else {
                    String message = "Không lưu được địa chỉ. Hãy kiểm tra dữ liệu rồi thử lại.";
                    if (response.errorBody() != null && response.code() == 422) {
                        try (okhttp3.ResponseBody error = response.errorBody()) {
                            message = JsonParser.parseString(error.string()).getAsJsonObject().get("message").getAsString();
                        } catch (Exception ignored) {
                            // Keep the generic message for a response without validation details.
                        }
                    }
                    Toast.makeText(VinmarkAddressesActivity.this, message, Toast.LENGTH_LONG).show();
                    if (response.code() == 404) load();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable error) {
                busy = false;
                if (!isFinishing() && !isDestroyed()) {
                    Toast.makeText(VinmarkAddressesActivity.this, "Không kết nối được với Vinmark.", Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private EditText field(LinearLayout parent, String hint, int type) {
        com.google.android.material.textfield.TextInputLayout box =
                new com.google.android.material.textfield.TextInputLayout(this);
        box.setHint(hint);
        box.setDefaultHintTextColor(android.content.res.ColorStateList.valueOf(VinmarkUi.MUTED));
        box.setBoxBackgroundMode(com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setBoxStrokeColor(VinmarkUi.FOREST);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        parent.addView(box, params);
        EditText field = new com.google.android.material.textfield.TextInputEditText(box.getContext());
        field.setInputType(type);
        field.setTextColor(VinmarkUi.INK);
        field.setSingleLine(true);
        box.addView(field, new LinearLayout.LayoutParams(-1, -2));
        return field;
    }
    private void label(LinearLayout parent, String value, int size) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(size >= 17 ? VinmarkUi.INK : VinmarkUi.MUTED);
        if (size >= 17) text.setTypeface(null, android.graphics.Typeface.BOLD);
        parent.addView(text);
    }

    private MaterialButton button(LinearLayout parent, String title, Runnable action) {
        MaterialButton button = new MaterialButton(this);
        button.setText(title);
        button.setAllCaps(false);
        button.setCornerRadius(dp(VinmarkUi.RADIUS));
        button.setMinHeight(dp(48));
        button.setTextColor(0xffffffff);
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(VinmarkUi.FOREST));
        button.setOnClickListener(view -> { if (!busy) action.run(); });
        parent.addView(button);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}

