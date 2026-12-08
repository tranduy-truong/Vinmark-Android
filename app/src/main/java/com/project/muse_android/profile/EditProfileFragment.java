package com.project.muse_android.profile;

import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.project.muse_android.R;
import com.project.muse_android.ui.VinmarkUi;
import com.project.muse_android.databinding.EditProfileScreenBinding;
import com.project.models.Notification;
import com.project.utils.SessionManager;
import com.project.models.User;
import com.project.models.Province;
import com.project.models.District;
import com.project.models.Ward;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class EditProfileFragment extends Fragment {

    private EditProfileScreenBinding binding;
    private SessionManager sessionManager;

    private String savedCity = null;
    private String savedDistrict = null;
    private String savedWard = null;

    private String currentProvinceCode = "";
    private String currentDistrictCode = "";

    private String tempAvatarBase64 = null;
    private Uri selectedImageUri = null;

    private final ActivityResultLauncher<String> pickImageLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && isAdded()) {
                    Glide.with(EditProfileFragment.this).load(uri).into(binding.ivProfile);
                    selectedImageUri = uri;
                    tempAvatarBase64 = null; // Clear base64 since we have raw URI now
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = EditProfileScreenBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionManager = new SessionManager(requireContext());

        // Fix header overlapping status bar
        com.project.utils.ViewUtils.applySystemBarsPadding(binding.header, true, false);

        // Fix content overlapping navigation bar
        com.project.utils.ViewUtils.applySystemBarsPadding(binding.nestedScrollView, false, true);

        binding.ivBack.setOnClickListener(v -> Navigation.findNavController(v).popBackStack());

        binding.ivNotification.setOnClickListener(v -> {
            Navigation.findNavController(v).navigate(R.id.navigation_notification);
        });

        binding.btnEditAvatar.setOnClickListener(v -> pickImageLauncher.launch("image/*"));

        if (com.project.network.HomeApiClient.usesVinmarkCatalog()) {
            setupVinmarkEditor();
            return;
        }

        binding.tvChangePassword.setOnClickListener(v -> {
            String newPassword = binding.etPassword.getText().toString().trim();
            if (newPassword.isEmpty() || newPassword.equals("**********")) {
                Toast.makeText(getContext(), "Vui lòng nhập mật khẩu mới trước khi đổi", Toast.LENGTH_SHORT).show();
                return;
            }

            if (newPassword.length() < 8) {
                Toast.makeText(getContext(), "Mật khẩu phải có ít nhất 8 ký tự", Toast.LENGTH_SHORT).show();
                return;
            }

            String token = sessionManager.getToken();
            String userId = sessionManager.getUserId();

            if (token != null && userId != null) {
                binding.tvChangePassword.setEnabled(false);
                binding.tvChangePassword.setText("Đang đổi...");

                Map<String, Object> userData = new HashMap<>();
                userData.put("password", newPassword);

                com.project.network.ApiClient.INSTANCE.getInstance().updateUser(userId, "Bearer " + token, userData).enqueue(new Callback<User>() {
                    @Override
                    public void onResponse(Call<User> call, Response<User> response) {
                        if (!isAdded()) return;
                        binding.tvChangePassword.setEnabled(true);
                        binding.tvChangePassword.setText(getString(R.string.change_password));

                        if (response.isSuccessful()) {
                            binding.etPassword.setText("**********"); // Đặt lại placeholder
                            Toast.makeText(getContext(), "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(getContext(), "Đổi mật khẩu thất bại: " + response.message(), Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<User> call, Throwable t) {
                        if (!isAdded()) return;
                        binding.tvChangePassword.setEnabled(true);
                        binding.tvChangePassword.setText(getString(R.string.change_password));
                        Toast.makeText(getContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
            } else {
                Toast.makeText(getContext(), "Không tìm thấy phiên đăng nhập", Toast.LENGTH_SHORT).show();
            }
        });

        binding.btnSave.setOnClickListener(v -> {
            String newName = binding.etName.getText().toString().trim();
            String newEmail = binding.etEmail.getText().toString().trim();
            String newPhone = binding.etPhone.getText().toString().trim();

            if (newName.isEmpty()) {
                Toast.makeText(getContext(), "Họ tên không được để trống", Toast.LENGTH_SHORT).show();
                return;
            }

            if (newEmail.isEmpty() && newPhone.isEmpty()) {
                Toast.makeText(getContext(), "Vui lòng nhập Email hoặc Số điện thoại", Toast.LENGTH_SHORT).show();
                return;
            }

            String token = sessionManager.getToken();
            String userId = sessionManager.getUserId();

            if (token != null && userId != null) {
                binding.btnSave.setEnabled(false);
                binding.btnSave.setText("Đang xử lý...");

                if (selectedImageUri != null) {
                    uploadAvatarAndSaveProfile(userId, token, newName, newEmail, newPhone);
                } else {
                    saveUserProfile(userId, token, newName, newEmail, newPhone);
                }
            } else {
                Toast.makeText(getContext(), "Không tìm thấy phiên đăng nhập", Toast.LENGTH_SHORT).show();
            }
        });

        // Setup item selection listeners for cascading dropdowns
        binding.spinnerCity.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                Province selectedProvince = (Province) parent.getItemAtPosition(position);
                loadDistricts(selectedProvince);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        binding.spinnerDistrict.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, android.view.View view, int position, long id) {
                District selectedDistrict = (District) parent.getItemAtPosition(position);
                loadWards(selectedDistrict);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });

        // Initialize fields to empty defaults (except password placeholder)
        binding.etPassword.setText("**********");
        binding.etStreet.setText("");
        binding.etAddressNote.setText("");
        binding.etAccountNumber.setText("");
        binding.etAccountName.setText("");
        binding.etBank.setText("");

        loadLocations();
        loadUserProfile();
    }

    private void setupVinmarkEditor() {
        int green = VinmarkUi.FOREST;
        int ink = VinmarkUi.INK;
        binding.getRoot().setBackgroundColor(VinmarkUi.PAPER);
        binding.header.setBackgroundColor(android.graphics.Color.WHITE);
        binding.header.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        binding.header.setMinHeight(dpVinmark(56));
        for (int i = 0; i < binding.header.getChildCount(); i++) {
            View child = binding.header.getChildAt(i);
            if (child instanceof android.widget.TextView) {
                android.widget.TextView title = (android.widget.TextView) child;
                title.setText("Thông tin cá nhân");
                title.setTextColor(ink);
                title.setTextSize(19);
                title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
                title.setMinHeight(dpVinmark(52));
                title.setGravity(android.view.Gravity.CENTER);
            }
        }
        binding.ivNotification.setVisibility(View.GONE);
        binding.ivBack.setImageResource(R.drawable.ic_vinmark_chevron);
        binding.ivBack.setRotation(90);
        binding.ivBack.setColorFilter(green);
        binding.ivBack.getLayoutParams().width = dpVinmark(48);
        binding.ivBack.getLayoutParams().height = dpVinmark(48);
        binding.ivBack.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        binding.ivBack.setContentDescription("Quay lại");
        android.widget.LinearLayout form = (android.widget.LinearLayout) binding.nestedScrollView.getChildAt(0);
        android.graphics.drawable.GradientDrawable card = new android.graphics.drawable.GradientDrawable();
        card.setColor(android.graphics.Color.WHITE);
        card.setCornerRadius(dpVinmark(12));
        card.setStroke(dpVinmark(1), VinmarkUi.LINE);
        form.setBackground(card);
        for (int i = 0; i < form.getChildCount(); i++) {
            View child = form.getChildAt(i);
            if (child instanceof android.widget.TextView
                    && ((android.widget.TextView) child).getLabelFor() == binding.etName.getId()) {
                ((android.widget.TextView) child).setText("Họ và tên *");
            }
        }
        android.widget.FrameLayout.LayoutParams formParams = (android.widget.FrameLayout.LayoutParams) form.getLayoutParams();
        formParams.setMargins(dpVinmark(12), dpVinmark(12), dpVinmark(12), dpVinmark(16));
        form.setLayoutParams(formParams);
        View avatarFrame = (View) binding.ivProfile.getParent();
        avatarFrame.getLayoutParams().width = dpVinmark(72);
        avatarFrame.getLayoutParams().height = dpVinmark(72);
        binding.btnEditAvatar.getLayoutParams().width = dpVinmark(40);
        binding.btnEditAvatar.getLayoutParams().height = dpVinmark(40);
        binding.btnEditAvatar.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));
        for (android.widget.EditText field : new android.widget.EditText[]{binding.etName, binding.etPhone, binding.etEmail, binding.etStreet}) {
            field.setTextColor(ink);
            field.setTextSize(15);
            field.setHintTextColor(VinmarkUi.MUTED);
            android.graphics.drawable.GradientDrawable outline = new android.graphics.drawable.GradientDrawable();
            outline.setColor(field == binding.etEmail ? 0xfff1f4ef : android.graphics.Color.WHITE);
            outline.setCornerRadius(dpVinmark(10));
            outline.setStroke(dpVinmark(1), 0xffdbe5d7);
            field.setBackground(outline);
            field.setMinHeight(dpVinmark(48));
        }
        binding.etName.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(255)});
        binding.etPhone.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(20)});
        binding.tvChangePassword.setTextColor(green);
        binding.tvChangePassword.setText("Đổi mật khẩu");
        binding.btnSave.setText("Lưu thay đổi");
        binding.btnSave.setAllCaps(false);
        binding.btnSave.setCornerRadius(dpVinmark(VinmarkUi.RADIUS));
        binding.btnSave.setMinHeight(dpVinmark(48));
        binding.btnSave.setTextSize(15);
        binding.btnSave.setTextColor(android.graphics.Color.WHITE);
        binding.btnSave.setBackgroundTintList(android.content.res.ColorStateList.valueOf(green));
        binding.legacyLocationFields.setVisibility(View.GONE);
        binding.legacyPaymentFields.setVisibility(View.GONE);
        binding.profilePasswordLabel.setVisibility(View.GONE);
        binding.etPassword.setVisibility(View.GONE);
        binding.profileAddressLabel.setText("Địa chỉ hồ sơ");
        binding.etEmail.setFocusable(false);
        binding.etEmail.setCursorVisible(false);
        binding.tvChangePassword.setOnClickListener(v -> showVinmarkPasswordDialog(this, sessionManager));
        binding.btnSave.setOnClickListener(v -> saveVinmarkProfile());
        String token = sessionManager.getVinmarkToken();
        binding.btnSave.setEnabled(false);
        if (token == null) {
            requireVinmarkLogin(this, sessionManager);
            return;
        }
        com.project.network.HomeApiClient.getCatalogApiService().getProfile("Bearer " + token).enqueue(new Callback<User>() {
            @Override
            public void onResponse(Call<User> call, Response<User> response) {
                if (binding == null) return;
                User profile = response.body();
                if (response.isSuccessful() && profile != null) {
                    binding.etName.setText(profile.getName());
                    binding.etEmail.setText(profile.getEmail());
                    binding.etPhone.setText(profile.getPhone());
                    binding.etStreet.setText(profile.getProfileAddress());
                    if (selectedImageUri == null) {
                        setAvatarImage(profile.getAvatar() == null ? null : profile.getAvatar().getUrl());
                    }
                    binding.btnSave.setEnabled(true);
                } else if (response.code() == 401) {
                    requireVinmarkLogin(EditProfileFragment.this, sessionManager);
                } else {
                    Toast.makeText(requireContext(), "Không tải được hồ sơ Vinmark", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<User> call, Throwable error) {
                if (binding != null) Toast.makeText(requireContext(), "Không kết nối được với Vinmark", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private int dpVinmark(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void saveVinmarkProfile() {
        String name = binding.etName.getText().toString().trim();
        if (name.isEmpty()) {
            binding.etName.setError("Vui lòng nhập họ tên");
            return;
        }
        String token = sessionManager.getVinmarkToken();
        if (token == null) {
            requireVinmarkLogin(this, sessionManager);
            return;
        }
        MultipartBody.Part avatar = selectedImageUri == null ? null : vinmarkAvatar(selectedImageUri);
        if (selectedImageUri != null && avatar == null) {
            Toast.makeText(requireContext(), "Không đọc được ảnh đại diện", Toast.LENGTH_SHORT).show();
            return;
        }
        MediaType text = MediaType.get("text/plain; charset=utf-8");
        binding.btnSave.setEnabled(false);
        binding.btnSave.setText("Đang lưu…");
        com.project.network.HomeApiClient.getCatalogApiService().updateProfile("Bearer " + token,
                RequestBody.create(name, text),
                RequestBody.create(binding.etPhone.getText().toString().trim(), text),
                RequestBody.create(binding.etStreet.getText().toString().trim(), text), avatar).enqueue(new Callback<User>() {
            @Override
            public void onResponse(Call<User> call, Response<User> response) {
                if (binding == null) return;
                binding.btnSave.setEnabled(true);
                binding.btnSave.setText("Lưu thay đổi");
                User user = response.body();
                if (response.isSuccessful() && user != null) {
                    sessionManager.saveUser(user.get_id(), user.getName(), user.getEmail());
                    sessionManager.saveAvatar(user.get_id(), user.getAvatar() == null ? null : user.getAvatar().getUrl());
                    Toast.makeText(requireContext(), "Đã lưu hồ sơ Vinmark", Toast.LENGTH_SHORT).show();
                    Navigation.findNavController(requireView()).popBackStack();
                } else if (response.code() == 401) {
                    requireVinmarkLogin(EditProfileFragment.this, sessionManager);
                } else {
                    Toast.makeText(requireContext(), profileError(response, "Không lưu được hồ sơ"), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<User> call, Throwable error) {
                if (binding == null) return;
                binding.btnSave.setEnabled(true);
                binding.btnSave.setText("Lưu thay đổi");
                Toast.makeText(requireContext(), "Không kết nối được với Vinmark", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private MultipartBody.Part vinmarkAvatar(Uri uri) {
        android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream bounds = requireContext().getContentResolver().openInputStream(uri)) {
            android.graphics.BitmapFactory.decodeStream(bounds, null, options);
            if (options.outWidth < 1 || options.outHeight < 1) return null;
            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 1024) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;
            try (InputStream input = requireContext().getContentResolver().openInputStream(uri)) {
                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(input, null, options);
                if (bitmap == null) return null;
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                try {
                    if (!bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, output)) return null;
                } finally {
                    bitmap.recycle();
                }
                return MultipartBody.Part.createFormData("avatar", "avatar.jpg",
                        RequestBody.create(output.toByteArray(), MediaType.get("image/jpeg")));
            }
        } catch (java.io.IOException | SecurityException error) {
            return null;
        }
    }

    static void showVinmarkPasswordDialog(Fragment fragment, SessionManager session) {
        String token = session.getVinmarkToken();
        if (token == null) {
            requireVinmarkLogin(fragment, session);
            return;
        }
        android.content.Context context = fragment.requireContext();
        android.widget.LinearLayout form = new android.widget.LinearLayout(context);
        form.setOrientation(android.widget.LinearLayout.VERTICAL);
        int padding = Math.round(24 * context.getResources().getDisplayMetrics().density);
        form.setPadding(padding, 0, padding, 0);
        android.widget.EditText current = passwordField(form, "Mật khẩu hiện tại");
        android.widget.EditText next = passwordField(form, "Mật khẩu mới");
        android.widget.EditText confirm = passwordField(form, "Nhập lại mật khẩu mới");
        androidx.appcompat.app.AlertDialog dialog = new com.google.android.material.dialog.MaterialAlertDialogBuilder(context)
                .setTitle("Đổi mật khẩu Vinmark").setView(form)
                .setNegativeButton("Hủy", null).setPositiveButton("Lưu", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(-1).setOnClickListener(view -> {
            if (current.length() == 0) {
                current.setError("Nhập mật khẩu hiện tại");
                return;
            }
            if (next.length() < 6) {
                next.setError("Mật khẩu phải có ít nhất 6 ký tự");
                return;
            }
            if (!next.getText().toString().contentEquals(confirm.getText())) {
                confirm.setError("Mật khẩu nhập lại không khớp");
                return;
            }
            com.google.gson.JsonObject body = new com.google.gson.JsonObject();
            body.addProperty("current_password", current.getText().toString());
            body.addProperty("new_password", next.getText().toString());
            body.addProperty("confirm_new_password", confirm.getText().toString());
            view.setEnabled(false);
            com.project.network.HomeApiClient.getCatalogApiService().changePassword("Bearer " + token, body)
                    .enqueue(new Callback<com.google.gson.JsonObject>() {
                        @Override
                        public void onResponse(Call<com.google.gson.JsonObject> call, Response<com.google.gson.JsonObject> response) {
                            if (!fragment.isAdded() || !dialog.isShowing()) return;
                            view.setEnabled(true);
                            if (response.isSuccessful() || response.code() == 401) {
                                dialog.dismiss();
                                if (response.isSuccessful()) Toast.makeText(context,
                                        "Đã đổi mật khẩu. Hãy đăng nhập lại.", Toast.LENGTH_LONG).show();
                                requireVinmarkLogin(fragment, session);
                            } else {
                                current.setError(profileError(response, "Không đổi được mật khẩu"));
                            }
                        }

                        @Override
                        public void onFailure(Call<com.google.gson.JsonObject> call, Throwable error) {
                            if (!dialog.isShowing()) return;
                            view.setEnabled(true);
                            Toast.makeText(context, "Không kết nối được với Vinmark", Toast.LENGTH_SHORT).show();
                        }
                    });
        }));
        dialog.show();
    }

    private static android.widget.EditText passwordField(android.widget.LinearLayout form, String hint) {
        android.widget.EditText field = new android.widget.EditText(form.getContext());
        field.setHint(hint);
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(field);
        return field;
    }

    static void requireVinmarkLogin(Fragment fragment, SessionManager session) {
        session.clearSession();
        android.content.Intent intent = new android.content.Intent(fragment.requireContext(), com.project.muse_android.auth.AuthActivity.class);
        intent.putExtra("from_profile", true);
        intent.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
        fragment.startActivity(intent);
    }

    private static String profileError(Response<?> response, String fallback) {
        if (response.code() != 422 || response.errorBody() == null) return fallback;
        try (okhttp3.ResponseBody error = response.errorBody()) {
            com.google.gson.JsonObject data = com.google.gson.JsonParser.parseString(error.string()).getAsJsonObject();
            if (data.has("message")) return data.get("message").getAsString();
            if (data.has("errors") && data.getAsJsonObject("errors").has("current_password")) {
                return data.getAsJsonObject("errors").getAsJsonArray("current_password").get(0).getAsString();
            }
        } catch (Exception ignored) {
            // Keep fallback when the validation response cannot be read.
        }
        return fallback;
    }

    private void uploadAvatarAndSaveProfile(String userId, String token, String name, String email, String phone) {
        okhttp3.MultipartBody.Part avatarPart = prepareImagePart(selectedImageUri);
        if (avatarPart == null) {
            Toast.makeText(getContext(), "Không thể chuẩn bị file ảnh", Toast.LENGTH_SHORT).show();
            binding.btnSave.setEnabled(true);
            binding.btnSave.setText("Lưu");
            return;
        }

        com.project.network.ApiClient.INSTANCE.getInstance().uploadAvatar(userId, avatarPart).enqueue(new Callback<User>() {
            @Override
            public void onResponse(Call<User> call, Response<User> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    User user = response.body();
                    // Save new avatar URL to cache
                    if (user.getAvatar() != null && user.getAvatar().getUrl() != null) {
                        String avatarUrl = user.getAvatar().getUrl();
                        if (avatarUrl.startsWith("/")) {
                            avatarUrl = "https://server-testing-ymn9.onrender.com" + avatarUrl;
                        }
                        sessionManager.saveAvatar(userId, avatarUrl);
                    }
                    // Step 2: Save the rest of the profile info
                    saveUserProfile(userId, token, name, email, phone);
                } else {
                    Toast.makeText(getContext(), "Không thể tải lên ảnh đại diện: " + response.message(), Toast.LENGTH_SHORT).show();
                    binding.btnSave.setEnabled(true);
                    binding.btnSave.setText("Lưu");
                }
            }

            @Override
            public void onFailure(Call<User> call, Throwable t) {
                if (!isAdded()) return;
                Toast.makeText(getContext(), "Lỗi tải ảnh lên: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                binding.btnSave.setEnabled(true);
                binding.btnSave.setText("Lưu");
            }
        });
    }

    private void saveUserProfile(String userId, String token, String name, String email, String phone) {
        Map<String, Object> userData = new HashMap<>();
        userData.put("name", name);
        if (email != null && !email.isEmpty()) {
            userData.put("email", email);
        }
        if (phone != null && !phone.isEmpty()) {
            userData.put("phone", phone);
        }

        // Prepare address data
        Map<String, Object> addressMap = new HashMap<>();
        addressMap.put("street", binding.etStreet.getText().toString().trim());
        addressMap.put("ward", binding.spinnerWard.getSelectedItem() != null ? binding.spinnerWard.getSelectedItem().toString() : "");
        addressMap.put("district", binding.spinnerDistrict.getSelectedItem() != null ? binding.spinnerDistrict.getSelectedItem().toString() : "");
        addressMap.put("province", binding.spinnerCity.getSelectedItem() != null ? binding.spinnerCity.getSelectedItem().toString() : "");
        addressMap.put("addressNote", binding.etAddressNote.getText().toString().trim());
        addressMap.put("isDefault", true);

        List<Map<String, Object>> addressList = new ArrayList<>();
        addressList.add(addressMap);
        userData.put("addresses", addressList);

        // Prepare payment data
        Map<String, Object> paymentMap = new HashMap<>();
        paymentMap.put("accountNumber", binding.etAccountNumber.getText().toString().trim());
        paymentMap.put("accountName", binding.etAccountName.getText().toString().trim());
        paymentMap.put("bank", binding.etBank.getText().toString().trim());
        userData.put("payment", paymentMap);

        com.project.network.ApiClient.INSTANCE.getInstance().updateUser(userId, "Bearer " + token, userData).enqueue(new Callback<User>() {
            @Override
            public void onResponse(Call<User> call, Response<User> response) {
                if (!isAdded()) return;
                binding.btnSave.setEnabled(true);
                binding.btnSave.setText("Lưu");

                if (response.isSuccessful() && response.body() != null) {
                    User user = response.body();
                    // Update local session
                    sessionManager.saveUser(user.get_id(), user.getName(), user.getEmail());
                    Toast.makeText(getContext(), "Thông tin đã được lưu thành công", Toast.LENGTH_SHORT).show();
                    Navigation.findNavController(requireView()).popBackStack();
                } else {
                    Toast.makeText(getContext(), "Không thể cập nhật thông tin: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<User> call, Throwable t) {
                if (!isAdded()) return;
                binding.btnSave.setEnabled(true);
                binding.btnSave.setText("Lưu");
                Toast.makeText(getContext(), "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private okhttp3.MultipartBody.Part prepareImagePart(Uri uri) {
        try {
            if (getContext() == null) return null;
            InputStream inputStream = getContext().getContentResolver().openInputStream(uri);
            if (inputStream == null) return null;

            File tempFile = new File(getContext().getCacheDir(), "temp_avatar.jpg");
            FileOutputStream outputStream = new FileOutputStream(tempFile);
            byte[] buffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, bytesRead);
            }
            outputStream.close();
            inputStream.close();

            RequestBody requestFile = RequestBody.create(
                    tempFile,
                    MediaType.parse(getContext().getContentResolver().getType(uri))
            );

            return okhttp3.MultipartBody.Part.createFormData("avatar", tempFile.getName(), requestFile);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private void loadLocations() {
        com.project.network.ApiClient.INSTANCE.getInstance().getProvinces("https://provinces.open-api.vn/api/?depth=1").enqueue(new Callback<List<Province>>() {
            @Override
            public void onResponse(Call<List<Province>> call, Response<List<Province>> response) {
                if (!isAdded()) return;
                List<Province> list;
                if (response.isSuccessful() && response.body() != null) {
                    list = response.body();
                } else {
                    list = getFallbackProvinces();
                }
                populateSpinner(list);
            }

            @Override
            public void onFailure(Call<List<Province>> call, Throwable t) {
                if (!isAdded()) return;
                populateSpinner(getFallbackProvinces());
            }
        });
    }

    private void populateSpinner(List<Province> list) {
        if (!isAdded()) return;
        ArrayAdapter<Province> adapter = new ArrayAdapter<>(requireContext(), R.layout.item_spinner_selected, list);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        binding.spinnerCity.setAdapter(adapter);

        // Auto-select city if already loaded
        if (savedCity != null) {
            selectSpinnerProvince(binding.spinnerCity, savedCity);
        }
    }

    private void loadDistricts(Province province) {
        if (province == null) return;
        final String provinceCode = province.getCode();
        currentProvinceCode = provinceCode;

        com.project.network.ApiClient.INSTANCE.getInstance().getProvinceDetails("https://provinces.open-api.vn/api/p/" + provinceCode + "?depth=2").enqueue(new Callback<Province>() {
            @Override
            public void onResponse(Call<Province> call, Response<Province> response) {
                if (!isAdded()) return;
                if (provinceCode == null || !provinceCode.equals(currentProvinceCode)) {
                    return; // Discard outdated response
                }
                List<District> list = null;
                if (response.isSuccessful() && response.body() != null) {
                    list = response.body().getDistricts();
                }
                if (list == null || list.isEmpty()) {
                    list = getFallbackDistricts(province);
                }
                populateDistricts(list);
            }

            @Override
            public void onFailure(Call<Province> call, Throwable t) {
                if (!isAdded()) return;
                if (provinceCode == null || !provinceCode.equals(currentProvinceCode)) {
                    return; // Discard outdated response
                }
                populateDistricts(getFallbackDistricts(province));
            }
        });
    }

    private void populateDistricts(List<District> list) {
        if (!isAdded()) return;
        ArrayAdapter<District> adapter = new ArrayAdapter<>(requireContext(), R.layout.item_spinner_selected, list);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        binding.spinnerDistrict.setAdapter(adapter);

        if (savedDistrict != null) {
            selectSpinnerDistrict(binding.spinnerDistrict, savedDistrict);
        }
    }

    private void loadWards(District district) {
        if (district == null) return;
        final String districtCode = district.getCode();
        currentDistrictCode = districtCode;

        com.project.network.ApiClient.INSTANCE.getInstance().getDistrictDetails("https://provinces.open-api.vn/api/d/" + districtCode + "?depth=2").enqueue(new Callback<District>() {
            @Override
            public void onResponse(Call<District> call, Response<District> response) {
                if (!isAdded()) return;
                if (districtCode == null || !districtCode.equals(currentDistrictCode)) {
                    return; // Discard outdated response
                }
                List<Ward> list = null;
                if (response.isSuccessful() && response.body() != null) {
                    list = response.body().getWards();
                }
                if (list == null || list.isEmpty()) {
                    list = getFallbackWards(district);
                }
                populateWards(list);
            }

            @Override
            public void onFailure(Call<District> call, Throwable t) {
                if (!isAdded()) return;
                if (districtCode == null || !districtCode.equals(currentDistrictCode)) {
                    return; // Discard outdated response
                }
                populateWards(getFallbackWards(district));
            }
        });
    }

    private void populateWards(List<Ward> list) {
        if (!isAdded()) return;
        ArrayAdapter<Ward> adapter = new ArrayAdapter<>(requireContext(), R.layout.item_spinner_selected, list);
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        binding.spinnerWard.setAdapter(adapter);

        if (savedWard != null) {
            selectSpinnerWard(binding.spinnerWard, savedWard);
        }
    }

    private void loadUserProfile() {
        String token = sessionManager.getToken();
        String cachedName = sessionManager.getUserName();
        String cachedEmail = sessionManager.getUserEmail();

        if (cachedName != null) {
            binding.etName.setText(cachedName);
        }
        if (cachedEmail != null) {
            binding.etEmail.setText(cachedEmail);
        }

        // Load cached avatar immediately for better UX
        String cachedAvatar = sessionManager.getAvatar(sessionManager.getUserId());
        setAvatarImage(cachedAvatar);

        if (token != null) {
            com.project.network.ApiClient.INSTANCE.getInstance().getProfile("Bearer " + token).enqueue(new Callback<User>() {
                @Override
                public void onResponse(Call<User> call, Response<User> response) {
                    if (!isAdded()) return;
                    if (response.isSuccessful() && response.body() != null) {
                        User user = response.body();
                        binding.etName.setText(user.getName());
                        binding.etEmail.setText(user.getEmail());
                        if (user.getPhone() != null) {
                            binding.etPhone.setText(user.getPhone());
                        }

                        if (user.getAvatar() != null && user.getAvatar().getUrl() != null && !user.getAvatar().getUrl().isEmpty()) {
                            String avatarUrl = user.getAvatar().getUrl();
                            setAvatarImage(avatarUrl);

                            // Cache the full URL
                            String fullCacheUrl = avatarUrl;
                            if (!avatarUrl.startsWith("http")) {
                                if (avatarUrl.startsWith("/")) {
                                    fullCacheUrl = "https://server-testing-ymn9.onrender.com" + avatarUrl;
                                } else {
                                    fullCacheUrl = "https://server-testing-ymn9.onrender.com/" + avatarUrl;
                                }
                            }
                            sessionManager.saveAvatar(user.get_id(), fullCacheUrl);
                        } else {
                            // Try local cache if server doesn't have it
                            String cached = sessionManager.getAvatar(user.get_id());
                            setAvatarImage(cached);
                        }

                        // Parse Address (filter default, otherwise take first one)
                        List<User.Address> addresses = user.getAddresses();
                        if (addresses != null && !addresses.isEmpty()) {
                            User.Address activeAddress = null;
                            for (User.Address addr : addresses) {
                                if (addr.isDefault()) {
                                    activeAddress = addr;
                                    break;
                                }
                            }
                            if (activeAddress == null) {
                                activeAddress = addresses.get(0);
                            }

                            binding.etStreet.setText(activeAddress.getStreet() != null ? activeAddress.getStreet() : "");
                            binding.etAddressNote.setText(activeAddress.getAddressNote() != null ? activeAddress.getAddressNote() : "");

                            savedCity = activeAddress.getProvince();
                            savedDistrict = activeAddress.getDistrict();
                            savedWard = activeAddress.getWard();

                            // Trigger cascade selection starting from City/Province
                            if (savedCity != null) {
                                selectSpinnerProvince(binding.spinnerCity, savedCity);
                            }
                        } else {
                            binding.etStreet.setText("");
                            binding.etAddressNote.setText("");
                            if (binding.spinnerCity.getAdapter() != null) {
                                binding.spinnerCity.setSelection(0);
                            }
                        }

                        // Parse Payment
                        User.Payment payment = user.getPayment();
                        if (payment != null) {
                            binding.etAccountNumber.setText(payment.getAccountNumber() != null ? payment.getAccountNumber() : "");
                            binding.etAccountName.setText(payment.getAccountName() != null ? payment.getAccountName() : "");
                            binding.etBank.setText(payment.getBank() != null ? payment.getBank() : "");
                        } else {
                            binding.etAccountNumber.setText("");
                            binding.etAccountName.setText("");
                            binding.etBank.setText("");
                        }

                        // Update cache
                        sessionManager.saveUser(user.get_id(), user.getName(), user.getEmail());
                    }
                }

                @Override
                public void onFailure(Call<User> call, Throwable t) {
                    // Fail silently, fall back to cached preferences
                }
            });
        }
    }

    private void setAvatarImage(String avatar) {
        if (avatar == null || avatar.isEmpty()) {
            binding.ivProfile.setImageResource(R.drawable.ic_profile_vector);
            return;
        }

        if (avatar.startsWith("http") || avatar.startsWith("/")) {
            String fullUrl = avatar;
            if (avatar.startsWith("/")) {
                fullUrl = "https://server-testing-ymn9.onrender.com" + avatar;
            }
            Glide.with(this)
                    .load(fullUrl)
                    .placeholder(R.drawable.ic_profile_vector)
                    .error(R.drawable.ic_profile_vector)
                    .into(binding.ivProfile);
        } else if (avatar.length() > 200 || !avatar.contains("/")) {
            // Likely Base64 or a weird relative path without slash
            try {
                byte[] decodedString = Base64.decode(avatar, Base64.DEFAULT);
                Glide.with(this)
                        .load(decodedString)
                        .placeholder(R.drawable.ic_profile_vector)
                        .error(R.drawable.ic_profile_vector)
                        .into(binding.ivProfile);
            } catch (Exception e) {
                // If Base64 fails, try treating it as relative path without leading slash
                String fullUrl = "https://server-testing-ymn9.onrender.com/" + avatar;
                Glide.with(this)
                        .load(fullUrl)
                        .placeholder(R.drawable.ic_profile_vector)
                        .error(R.drawable.ic_profile_vector)
                        .into(binding.ivProfile);
            }
        } else {
            // Likely relative path without leading slash
            String fullUrl = "https://server-testing-ymn9.onrender.com/" + avatar;
            Glide.with(this)
                    .load(fullUrl)
                    .placeholder(R.drawable.ic_profile_vector)
                    .error(R.drawable.ic_profile_vector)
                    .into(binding.ivProfile);
        }
    }

    private void selectSpinnerProvince(Spinner spinner, String value) {
        if (value == null || value.isEmpty()) return;
        ArrayAdapter<Province> adapter = (ArrayAdapter<Province>) spinner.getAdapter();
        if (adapter != null) {
            for (int i = 0; i < adapter.getCount(); i++) {
                Province p = adapter.getItem(i);
                String name = p.getName().toLowerCase();
                String valLower = value.toLowerCase();

                if (name.equals(valLower)
                        || name.contains(valLower)
                        || valLower.contains(name)
                        || (valLower.replace("tp.", "thành phố").trim().contains(name))
                        || (name.replace("thành phố", "tp.").trim().contains(valLower))) {
                    spinner.setSelection(i);
                    savedCity = null; // Clear ONLY when matched
                    break;
                }
            }
        }
    }

    private void selectSpinnerDistrict(Spinner spinner, String value) {
        if (value == null || value.isEmpty()) return;
        ArrayAdapter<District> adapter = (ArrayAdapter<District>) spinner.getAdapter();
        if (adapter != null) {
            for (int i = 0; i < adapter.getCount(); i++) {
                District d = adapter.getItem(i);
                String name = d.getName().toLowerCase();
                String valLower = value.toLowerCase();

                if (name.equals(valLower)
                        || name.contains(valLower)
                        || valLower.contains(name)
                        || (valLower.replace("q.", "quận").trim().contains(name))
                        || (name.replace("quận", "q.").trim().contains(valLower))
                        || (valLower.replace("h.", "huyện").trim().contains(name))
                        || (name.replace("huyện", "h.").trim().contains(valLower))) {
                    spinner.setSelection(i);
                    savedDistrict = null; // Clear ONLY when matched
                    break;
                }
            }
        }
    }

    private void selectSpinnerWard(Spinner spinner, String value) {
        if (value == null || value.isEmpty()) return;
        ArrayAdapter<Ward> adapter = (ArrayAdapter<Ward>) spinner.getAdapter();
        if (adapter != null) {
            for (int i = 0; i < adapter.getCount(); i++) {
                Ward w = adapter.getItem(i);
                String name = w.getName().toLowerCase();
                String valLower = value.toLowerCase();

                if (name.equals(valLower)
                        || name.contains(valLower)
                        || valLower.contains(name)
                        || (valLower.replace("p.", "phường").trim().contains(name))
                        || (name.replace("phường", "p.").trim().contains(valLower))
                        || (valLower.replace("x.", "xã").trim().contains(name))
                        || (name.replace("xã", "x.").trim().contains(valLower))) {
                    spinner.setSelection(i);
                    savedWard = null; // Clear ONLY when matched
                    break;
                }
            }
        }
    }

    private String convertUriToBase64(Uri uri) {
        try {
            if (getContext() == null) return null;
            InputStream inputStream = getContext().getContentResolver().openInputStream(uri);
            if (inputStream == null) return null;

            // Decode dimensions first to avoid loading huge bitmap into memory
            android.graphics.BitmapFactory.Options options = new android.graphics.BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            android.graphics.BitmapFactory.decodeStream(inputStream, null, options);
            inputStream.close();

            // Downscale image if larger than 300px
            int maxDim = Math.max(options.outWidth, options.outHeight);
            int sampleSize = 1;
            if (maxDim > 300) {
                sampleSize = maxDim / 300;
            }

            options.inJustDecodeBounds = false;
            options.inSampleSize = sampleSize;

            // Load and decode actual scaled bitmap
            inputStream = getContext().getContentResolver().openInputStream(uri);
            android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(inputStream, null, options);
            inputStream.close();

            if (bitmap == null) return null;

            // Compress to JPEG with 70% quality to get a tiny payload (<30KB)
            ByteArrayOutputStream byteBuffer = new ByteArrayOutputStream();
            bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 70, byteBuffer);
            byte[] byteArray = byteBuffer.toByteArray();

            return Base64.encodeToString(byteArray, Base64.DEFAULT);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private List<Province> getFallbackProvinces() {
        List<Province> list = new ArrayList<>();
        String[] provinceNames = {
                "Thành phố Hà Nội", "Thành phố Hồ Chí Minh", "Thành phố Hải Phòng", "Thành phố Đà Nẵng", "Thành phố Cần Thơ",
                "Tỉnh Hà Giang", "Tỉnh Cao Bằng", "Tỉnh Bắc Kạn", "Tỉnh Tuyên Quang", "Tỉnh Lào Cai", "Tỉnh Điện Biên",
                "Tỉnh Lai Châu", "Tỉnh Sơn La", "Tỉnh Yên Bái", "Tỉnh Hoà Bình", "Tỉnh Thái Nguyên", "Tỉnh Lạng Sơn",
                "Tỉnh Quảng Ninh", "Tỉnh Bắc Giang", "Tỉnh Phú Thọ", "Tỉnh Vĩnh Phúc", "Tỉnh Bắc Ninh", "Tỉnh Hải Dương",
                "Tỉnh Hưng Yên", "Tỉnh Thái Bình", "Tỉnh Hà Nam", "Tỉnh Nam Định", "Tỉnh Ninh Bình", "Tỉnh Thanh Hóa",
                "Tỉnh Nghệ An", "Tỉnh Hà Tĩnh", "Tỉnh Quảng Bình", "Tỉnh Quảng Trị", "Tỉnh Thừa Thiên Huế", "Tỉnh Quảng Nam",
                "Tỉnh Quảng Ngãi", "Tỉnh Bình Định", "Tỉnh Phú Yên", "Tỉnh Khánh Hòa", "Tỉnh Ninh Thuận", "Tỉnh Bình Thuận",
                "Tỉnh Kon Tum", "Tỉnh Gia Lai", "Tỉnh Đắk Lắk", "Tỉnh Đắk Nông", "Tỉnh Lâm Đồng", "Tỉnh Bình Phước",
                "Tỉnh Tây Ninh", "Tỉnh Bình Dương", "Tỉnh Đồng Nai", "Tỉnh Bà Rịa - Vũng Tàu", "Tỉnh Long An", "Tỉnh Tiền Giang",
                "Tỉnh Bến Tre", "Tỉnh Trà Vinh", "Tỉnh Vĩnh Long", "Tỉnh Đồng Tháp", "Tỉnh An Giang", "Tỉnh Kiên Giang",
                "Tỉnh Hậu Giang", "Tỉnh Sóc Trăng", "Tỉnh Bạc Liêu", "Tỉnh Cà Mau"
        };
        for (int i = 0; i < provinceNames.length; i++) {
            list.add(new Province(provinceNames[i], String.valueOf(i + 1), ""));
        }
        return list;
    }

    private List<District> getFallbackDistricts(Province province) {
        List<District> list = new ArrayList<>();
        if (savedDistrict != null) {
            list.add(new District(savedDistrict, "1"));
        } else {
            list.add(new District("Quận / Huyện mặc định", "1"));
        }
        return list;
    }

    private List<Ward> getFallbackWards(District district) {
        List<Ward> list = new ArrayList<>();
        if (savedWard != null) {
            list.add(new Ward(savedWard, "1"));
        } else {
            list.add(new Ward("Phường / Xã mặc định", "1"));
        }
        return list;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}


