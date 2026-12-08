package com.project.muse_android.profile;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.network.HomeApiClient;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public final class VinmarkSupportActivity extends AppCompatActivity {
    private TextInputLayout name, phone, email, message;
    private TextView feedback;
    private MaterialButton submit;
    private Call<JsonObject> sending;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(VinmarkUi.PAPER);
        LinearLayout header = VinmarkUi.toolbar(this, "Liên hệ hỗ trợ", this::finish);
        root.addView(header);
        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), dp(16), dp(16), dp(16));
        form.setBackgroundResource(R.drawable.bg_vinmark_card);
        LinearLayout wrapper = new LinearLayout(this);
        wrapper.setPadding(dp(12), dp(12), dp(12), dp(12));
        wrapper.addView(form, new LinearLayout.LayoutParams(-1, -2));
        scroll.addView(wrapper);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        name = field(form, "Họ và tên *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS, 255, 1, "name");
        phone = field(form, "Số điện thoại *", InputType.TYPE_CLASS_PHONE, 15, 1, "phone");
        email = field(form, "Email *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 255, 1, "email");
        message = field(form, "Nội dung phản hồi *", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 4000, 4, "message");
        feedback = new TextView(this);
        feedback.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        feedback.setPadding(0, 0, 0, dp(8));
        form.addView(feedback);
        submit = new MaterialButton(this);
        submit.setText("Gửi phản hồi");
        submit.setAllCaps(false);
        submit.setTextColor(0xffffffff);
        submit.setBackgroundTintList(ColorStateList.valueOf(VinmarkUi.FOREST));
        submit.setCornerRadius(dp(10));
        submit.setOnClickListener(view -> send());
        form.addView(submit, new LinearLayout.LayoutParams(-1, dp(54)));
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            header.setPadding(0, bars.top, 0, 0);
            view.setPadding(bars.left, 0, bars.right, Math.max(bars.bottom, keyboard));
            return insets;
        });
        setContentView(root);
    }

    private TextInputLayout field(LinearLayout form, String label, int type, int limit, int lines, String extra) {
        TextInputLayout box = new TextInputLayout(this);
        box.setHint(label);
        box.setDefaultHintTextColor(ColorStateList.valueOf(VinmarkUi.MUTED));
        box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setBoxStrokeColor(VinmarkUi.FOREST);
        TextInputEditText input = new TextInputEditText(box.getContext());
        input.setId(View.generateViewId());
        input.setInputType(type);
        input.setMinLines(lines);
        input.setGravity(Gravity.TOP);
        input.setTextColor(VinmarkUi.INK);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        input.setText(getIntent().getStringExtra(extra));
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        form.addView(box, params);
        return box;
    }

    private String value(TextInputLayout box) {
        return box.getEditText().getText().toString().trim();
    }

    private void send() {
        if (sending != null) return;
        feedback.setText("");
        name.setError(value(name).isEmpty() ? "Nhập họ và tên" : null);
        phone.setError(value(phone).matches("[0-9]{10,15}") ? null : "Nhập từ 10 đến 15 chữ số");
        email.setError(Patterns.EMAIL_ADDRESS.matcher(value(email)).matches() ? null : "Nhập email hợp lệ");
        message.setError(value(message).isEmpty() ? "Nhập nội dung phản hồi" : null);
        if (name.getError() != null || phone.getError() != null || email.getError() != null || message.getError() != null) return;
        JsonObject data = new JsonObject();
        data.addProperty("name", value(name));
        data.addProperty("phone", value(phone));
        data.addProperty("email", value(email));
        data.addProperty("message", value(message));
        submit.setText("Đang gửi…");
        submit.setEnabled(false);
        sending = HomeApiClient.getCatalogApiService().sendContact(data);
        sending.enqueue(new Callback<JsonObject>() {
            @Override public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (isDestroyed() || isFinishing()) return;
                restoreButton();
                JsonObject body = response.body();
                if (response.code() == 201 && body != null && body.has("id") && !body.get("id").isJsonNull()) {
                    message.getEditText().setText("");
                    feedback.setTextColor(VinmarkUi.FOREST);
                    feedback.setText("Vinmark đã nhận được phản hồi của bạn. Mã #" + body.get("id").getAsString());
                    return;
                }
                showError(response.code() == 429 ? "Bạn vừa gửi nhiều lần. Hãy thử lại sau ít phút."
                        : "Không gửi được phản hồi. Hãy thử lại.");
                if (response.code() == 422 && response.errorBody() != null) {
                    try (okhttp3.ResponseBody error = response.errorBody()) {
                        JsonObject fields = JsonParser.parseString(error.string()).getAsJsonObject().getAsJsonObject("errors");
                        showFieldError(fields, "name", name);
                        showFieldError(fields, "phone", phone);
                        showFieldError(fields, "email", email);
                        showFieldError(fields, "message", message);
                    } catch (RuntimeException | java.io.IOException ignored) {
                        // Keep the generic failure message.
                    }
                }
            }

            @Override public void onFailure(Call<JsonObject> call, Throwable failure) {
                if (isDestroyed() || isFinishing()) return;
                restoreButton();
                showError("Không kết nối được với Vinmark. Hãy thử lại.");
            }
        });
    }

    private void showFieldError(JsonObject fields, String key, TextInputLayout box) {
        if (fields == null) return;
        JsonElement errors = fields.get(key);
        if (errors != null && errors.isJsonArray() && errors.getAsJsonArray().size() > 0) {
            box.setError(errors.getAsJsonArray().get(0).getAsString());
        }
    }

    private void restoreButton() {
        sending = null;
        submit.setText("Gửi phản hồi");
        submit.setEnabled(true);
    }

    private void showError(String text) {
        feedback.setTextColor(VinmarkUi.ERROR);
        feedback.setText(text);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
