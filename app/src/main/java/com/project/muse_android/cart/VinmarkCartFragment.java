package com.project.muse_android.cart;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.ProgressBar;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import android.os.Bundle;
import android.content.Intent;
import com.project.muse_android.auth.AuthActivity;
import com.project.utils.SessionManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;


import androidx.activity.OnBackPressedCallback;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.project.models.Product;
import com.project.muse_android.ui.VinmarkUi;
import com.project.models.VinmarkAddress;
import com.project.models.VinmarkPayment;
import com.project.models.VinmarkPromotionQuote;
import com.project.network.HomeApiClient;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class VinmarkCartFragment extends androidx.fragment.app.Fragment {
    private static final String REQUEST_ID = "request_id";
    private static final int BACKGROUND = VinmarkUi.PAPER;
    private static final int GREEN = VinmarkUi.FOREST;
    private static final int INK = VinmarkUi.INK;
    private static final int MUTED = VinmarkUi.MUTED;
    private LinearLayout content;
    private LinearLayout footer;
    private TextView heading;
    private View backButton;
    private String quantityErrorId;
    private String quantityError;
    private ScrollView scroll;
    private boolean checkout;
    private String paymentMethod = "cash";
    private boolean completed;
    private String couponCode = "";
    private String couponDraft = "";
    private android.widget.EditText couponInput;
    private boolean restoreCouponFocus;
    private int couponSelection;
    private String promoKey;
    private String promoMessage;
    private VinmarkPromotionQuote promotion;
    private Call<VinmarkPromotionQuote> promoRequest;
    private boolean promoEndpointMissing;
    private List<Product> products;
    private boolean submitting;
    private SessionManager session;
    private boolean awaitingLogin;
    private boolean returningFromAddresses;
    private boolean firstViewResume;
    private VinmarkAddress deliveryAddress;
    private JsonObject onlineCart;
    private String checkoutError;
    private String deliveryUserId;

    static SharedPreferences cart(Context context) {
        return context.getSharedPreferences("vinmark_cart", Context.MODE_PRIVATE);
    }

    public static void addProduct(Context context, Product product) {
        SessionManager session = new SessionManager(context);
        String token = session.getVinmarkToken();
        if (token != null) {
            JsonArray items = new JsonArray();
            items.add(quantityItem(product.getId(), 1));
            updateOnlineCart(token, "add", items, new Callback<JsonObject>() {
                @Override
                public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                    if (response.code() == 401) session.clearInvalidVinmarkSession(token);
                    Toast.makeText(context, response.isSuccessful() ? "Đã thêm vào giỏ hàng"
                            : response.code() == 401 ? "Phiên Vinmark đã hết hạn. Hãy đăng nhập lại."
                            : "Không thể thêm sản phẩm vào giỏ hàng", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onFailure(Call<JsonObject> call, Throwable error) {
                    Toast.makeText(context, "Không nhận được phản hồi. Hãy kiểm tra giỏ hàng.", Toast.LENGTH_SHORT).show();
                }
            });
            return;
        }
        SharedPreferences cart = cart(context);
        int quantity = cart.getInt(product.getId(), 0);
        if (quantity >= product.getStock() || quantity >= 999) {
            Toast.makeText(context, "Đã đạt số lượng tối đa trong giỏ", Toast.LENGTH_SHORT).show();
            return;
        }
        cart.edit().putInt(product.getId(), quantity + 1).remove(REQUEST_ID).apply();
        Toast.makeText(context, "Đã thêm vào giỏ hàng", Toast.LENGTH_SHORT).show();
    }

    @Override
    public View onCreateView(android.view.LayoutInflater inflater, android.view.ViewGroup container, Bundle state) {

        session = new SessionManager(requireContext());
        LinearLayout root = column();
        root.setBackgroundColor(BACKGROUND);
        boolean inTab = getActivity() instanceof com.project.muse_android.main.MainActivity;
        LinearLayout header = VinmarkUi.toolbar(requireContext(), "Giỏ hàng", this::goBack, !inTab);
        backButton = header.getChildAt(0);
        heading = (TextView) header.getChildAt(1);
        heading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(inTab ? 16 : 4), dp(8), dp(16), dp(8));
        heading.setTextSize(inTab ? 24 : 19);
        if (inTab) backButton.setVisibility(View.GONE);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int bottom = insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()
                    | WindowInsetsCompat.Type.mandatorySystemGestures()).bottom;
            view.setPadding(bars.left, 0, bars.right, inTab ? 0 : bottom);
            header.setPadding(0, bars.top, 0, 0);
            return insets;
        });
        root.addView(header);
        if (!inTab) {
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(requireActivity().getWindow(), false);
            requireActivity().getWindow().setStatusBarColor(Color.TRANSPARENT);
            androidx.core.view.WindowCompat.getInsetsController(requireActivity().getWindow(),
                    requireActivity().getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        }
        scroll = new ScrollView(requireContext());
        scroll.setFillViewport(true);
        content = column();
        content.setPadding(dp(16), dp(16), dp(16), dp(8));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        footer = column();
        footer.setPadding(dp(16), dp(10), dp(16), dp(10));
        footer.setBackgroundColor(Color.WHITE);
        root.addView(footer);
        return root;
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        firstViewResume = true;
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goBack();
            }
        });
        if (state != null) {
            checkout = state.getBoolean("checkout");
            paymentMethod = state.getString("paymentMethod", "cash");
            couponCode = state.getString("couponCode", "");
            couponDraft = state.getString("couponDraft", couponCode);
        }
        loadProducts();
    }

    @Override public void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putBoolean("checkout", checkout);
        state.putString("paymentMethod", paymentMethod);
        state.putString("couponCode", couponCode);
        state.putString("couponDraft", couponInput == null ? couponDraft : couponInput.getText().toString());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (awaitingLogin) {
            awaitingLogin = false;
            loadProducts();
        } else if (returningFromAddresses) {
            returningFromAddresses = false;
            loadDeliveryAddress();
        } else if (!firstViewResume && !submitting && !completed && !checkout) {
            loadProducts();
        }
        firstViewResume = false;
    }

    private void openLogin() {
        awaitingLogin = true;
        Intent intent = new Intent(requireContext(), AuthActivity.class);
        intent.putExtra("from_checkout", true);
        startActivity(intent);
    }

    private void loadProducts() {
        if (submitting) return;
        clearPage();
        String token = session.getVinmarkToken();
        String userId = session.getUserId();
        if (!java.util.Objects.equals(deliveryUserId, userId)) {
            deliveryAddress = null;
            deliveryUserId = userId;
        }
        VinmarkPendingOrder pending = new VinmarkPendingOrder(requireContext(), userId);
        JsonObject unresolved = pending.read();
        if (token != null && unresolved != null) {
            showPendingOrder(pending, unresolved, token,
                    "Chưa nhận được kết quả đơn hàng. Kiểm tra lại để tiếp tục.");
            return;
        }
        showProgress("Đang tải giỏ hàng…");
        if (token == null) {
            onlineCart = null;
            loadCatalog();
            return;
        }
        SharedPreferences guest = cart(requireContext());
        JsonArray items = new JsonArray();
        guest.getAll().forEach((id, value) -> {
            if (value instanceof Integer) items.add(quantityItem(id, (Integer) value));
        });
        Callback<JsonObject> callback = new Callback<JsonObject>() {
            @Override
            public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                if (getView() == null) return;
                if (response.code() == 401) {
                    session.clearInvalidVinmarkSession(token);
                    loadProducts();
                } else if (!token.equals(session.getVinmarkToken())) {
                    loadProducts();
                } else if (response.isSuccessful() && response.body() != null) {
                    onlineCart = response.body();
                    if (items.size() > 0) {
                        SharedPreferences.Editor edit = guest.edit().remove(REQUEST_ID);
                        boolean skipped = false;
                        for (int index = 0; index < items.size(); index++) {
                            JsonObject item = items.get(index).getAsJsonObject();
                            String id = item.get("id").getAsString();
                            if (onlineCart.has(id) && onlineCart.get(id).getAsInt() >= item.get("quantity").getAsInt()) {
                                edit.remove(id);
                            } else {
                                skipped = true;
                            }
                        }
                        edit.apply();
                        if (skipped) Toast.makeText(requireContext(),
                                "Một số món trong giỏ khách chưa chuyển được vì tồn kho đã thay đổi.", Toast.LENGTH_LONG).show();
                    }
                    refreshCartBadge();
                    loadCatalog();
                } else {
                    showLoadError();
                }
            }

            @Override
            public void onFailure(Call<JsonObject> call, Throwable error) {
                if (getView() != null) showLoadError();
            }
        };
        if (items.size() == 0) {
            HomeApiClient.getCatalogApiService().getCart("Bearer " + token).enqueue(callback);
        } else {
            updateOnlineCart(token, "merge", items, callback);
        }
    }

    private void loadCatalog() {
        HomeApiClient.getCatalogApiService().searchProducts(null).enqueue(new Callback<List<Product>>() {
            @Override
            public void onResponse(Call<List<Product>> call, Response<List<Product>> response) {
                if (getView() == null) return;
                if (response.isSuccessful() && response.body() != null) {
                    products = response.body();
                    loadDeliveryAddress();
                } else {
                    showLoadError();
                }
            }

            @Override
            public void onFailure(Call<List<Product>> call, Throwable error) {
                if (getView() != null) showLoadError();
            }
        });
    }

    private void showLoadError() {
        clearPage();
        showState("Không tải được giỏ hàng", "Hãy kiểm tra kết nối với Vinmark rồi thử lại.");
        footer.addView(action("Thử lại", true, this::loadProducts));
    }

    private void loadDeliveryAddress() {
        String token = session.getVinmarkToken();
        if (token == null) {
            deliveryAddress = null;
            render();
            return;
        }
        clearPage();
        showProgress("Đang tải địa chỉ giao hàng…");
        HomeApiClient.getCatalogApiService().getAddresses("Bearer " + token).enqueue(new Callback<List<VinmarkAddress>>() {
            @Override
            public void onResponse(Call<List<VinmarkAddress>> call, Response<List<VinmarkAddress>> response) {
                if (getView() == null) return;
                if (response.code() == 401) {
                    session.clearInvalidVinmarkSession(token);
                    loadProducts();
                    return;
                }
                if (!token.equals(session.getVinmarkToken())) {
                    loadProducts();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    deliveryAddress = response.body().stream().filter(address -> address.primary).findFirst().orElse(null);
                }
                render();
            }

            @Override
            public void onFailure(Call<List<VinmarkAddress>> call, Throwable error) {
                if (getView() == null) return;
                render();
                Toast.makeText(requireContext(), "Không tải được địa chỉ giao hàng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void render() {
        clearPage();
        heading.setText(checkout ? "Xác nhận đơn hàng" : "Giỏ hàng");
        backButton.setVisibility(checkout || !(getActivity() instanceof com.project.muse_android.main.MainActivity)
                ? View.VISIBLE : View.GONE);
        LinearLayout summary = checkout ? card() : null;
        if (summary != null) text(summary, "Sản phẩm trong đơn", 17, INK, true);

        SharedPreferences cart = cart(requireContext());
        JsonArray items = new JsonArray();
        double total = 0;
        boolean available = true;
        int visibleItems = 0;
        for (Product product : products) {
            String id = product.getId();
            int quantity = onlineCart == null ? cart.getInt(id, 0)
                    : onlineCart.has(id) ? onlineCart.get(id).getAsInt() : 0;
            if (quantity == 0) continue;
            visibleItems++;
            boolean inStock = quantity <= product.getStock();
            available &= inStock;
            if (checkout) {
                productRow(summary, product, quantity, inStock);
            } else {
                LinearLayout itemCard = card();
                productRow(itemCard, product, quantity, inStock);
                LinearLayout controls = new LinearLayout(requireContext());
                controls.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                itemCard.addView(controls);
                VinmarkQuantityStepper stepper = new VinmarkQuantityStepper(requireContext(),
                        () -> changeQuantity(id, quantity - 1), () -> changeQuantity(id, quantity + 1));
                stepper.render(quantity, !submitting && quantity > 1,
                        !submitting && quantity < product.getStock() && quantity < 999);
                controls.addView(stepper);
                MaterialButton remove = action("Xóa", false, () -> changeQuantity(id, 0));
                remove.setContentDescription("Xóa " + product.getName());
                remove.setEnabled(!submitting);
                LinearLayout.LayoutParams removeParams = new LinearLayout.LayoutParams(-2, dp(48));
                removeParams.leftMargin = dp(10);
                controls.addView(remove, removeParams);
                if (id.equals(quantityErrorId)) text(itemCard, quantityError, 13, 0xFF9C342A, true);
            }

            JsonObject item = new JsonObject();
            item.addProperty("id", id);
            item.addProperty("quantity", quantity);
            item.addProperty("price", product.getSaleUnitPrice());
            items.add(item);
            total += product.getSaleUnitPrice() * quantity;
        }

        for (String key : onlineCart == null ? cart.getAll().keySet() : onlineCart.keySet()) {
            if (key.equals(REQUEST_ID) || products.stream().anyMatch(product -> key.equals(product.getId()))) continue;
            visibleItems++;
            available = false;
            LinearLayout unavailable = card();
            text(unavailable, "Sản phẩm #" + key + " hiện đã ngừng bán", 15, INK, true);
            unavailable.addView(action("Xóa khỏi giỏ", false, () -> changeQuantity(key, 0)));
        }

        if (visibleItems == 0) {
            clearPromotion();
            content.removeAllViews();
            content.setGravity(Gravity.CENTER);
            ImageView icon = new ImageView(requireContext());
            icon.setImageResource(com.project.muse_android.R.drawable.ic_vinmark_cart);
            content.addView(icon, new LinearLayout.LayoutParams(dp(72), dp(72)));
            TextView title = text(content, "Giỏ hàng trống", 20, INK, true);
            title.setGravity(Gravity.CENTER);
            title.setPadding(0, dp(12), 0, dp(4));
            TextView hint = text(content, "Thêm sản phẩm để bắt đầu mua sắm cùng Vinmark.", 15, MUTED, false);
            hint.setGravity(Gravity.CENTER);
            MaterialButton shop = action("Tiếp tục mua sắm", true, this::leaveCart);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
            params.topMargin = dp(12);
            content.addView(shop, params);
            return;
        }

        LinearLayout delivery = card();
        View deliveryCard = (View) delivery.getParent();
        content.removeView(deliveryCard);
        content.addView(deliveryCard, 0);
        TextView deliveryTitle = text(delivery, "Giao tận nơi", 17, INK, true);
        deliveryTitle.setCompoundDrawablesRelativeWithIntrinsicBounds(com.project.muse_android.R.drawable.ic_vinmark_pin, 0, 0, 0);
        deliveryTitle.setCompoundDrawablePadding(dp(8));
        if (deliveryAddress != null) {
            text(delivery, deliveryAddress.location(), 15, INK, true);
            String recipient = android.text.TextUtils.join(" · ", java.util.stream.Stream
                    .of(deliveryAddress.fullName, deliveryAddress.phone)
                    .filter(value -> value != null && !value.isEmpty()).toArray());
            if (!recipient.isEmpty()) text(delivery, recipient, 14, MUTED, false);
        }
        delivery.addView(action(deliveryAddress == null ? "Chọn địa chỉ giao hàng" : "Thay đổi địa chỉ", false, () -> {
            if (session.getVinmarkToken() == null) {
                openLogin();
            } else {
                returningFromAddresses = true;
                startActivity(new Intent(requireContext(), com.project.muse_android.address.VinmarkAddressesActivity.class)
                        .putExtra(com.project.muse_android.address.VinmarkAddressesActivity.SELECT_FOR_CART, true));
            }
        }));

        if (available && !completed) requestPromotion(items);
        else clearPromotion();
        if (promotion != null && promotion.rows != null) {
            for (VinmarkPromotionQuote.Row row : promotion.rows) {
                if (!row.gift) continue;
                LinearLayout gift = checkout ? summary : card();
                text(gift, row.name + " ×" + row.quantity, 15, INK, true);
                text(gift, "Quà tặng giá 0đ", 14, GREEN, true);
            }
        }
        LinearLayout totals = card();
        amountRow(totals, "Tiền hàng", money(promotion == null ? total : promotion.subtotal), false);
        if (promotion != null) {
            if (promotion.discount > 0) {
                amountRow(totals, "Mã " + promotion.code, "−" + money(promotion.discount), false);
            }
            total = promotion.total;
        }
        if (promotion != null && promotion.unavailableGifts) {
            text(totals, "Một số suất quà đã hết hàng.", 14, MUTED, false);
        }
        amountRow(totals, "Phí giao hàng", "Miễn phí", false);
        View line = new View(requireContext());
        line.setBackgroundColor(VinmarkUi.LINE);
        LinearLayout.LayoutParams divider = new LinearLayout.LayoutParams(-1, dp(1));
        divider.setMargins(0, dp(8), 0, dp(8));
        totals.addView(line, divider);
        amountRow(totals, "Tổng thanh toán", money(total), true);
        if (!promoEndpointMissing) couponRow();
        LinearLayout payment = card();
        text(payment, "Thanh toán", 17, INK, true);
        if (checkout) {
            android.widget.RadioGroup methods = new android.widget.RadioGroup(requireContext());
            payment.addView(methods);
            addPaymentMethod(methods, "Thanh toán khi nhận hàng (COD)", "cash");
            addPaymentMethod(methods, "Chuyển khoản ngân hàng", "payos");
        } else {
            text(payment, "COD hoặc chuyển khoản QR", 15, GREEN, false);
        }

        if (!checkout) {
            MaterialButton next = action(submitting ? "Đang cập nhật giỏ hàng…" : "Tiếp tục · " + money(total), true, () -> {
                checkout = true;
                loadProducts();
                scroll.scrollTo(0, 0);
            });
            next.setEnabled(available && !submitting);
            footer.addView(next);
            return;
        }

        if (session.getVinmarkToken() == null) {
            MaterialButton login = action("Đăng nhập Vinmark", true, this::openLogin);
            login.setEnabled(available);
            footer.addView(login);
            return;
        }
        if (checkoutError != null) {
            text(footer, checkoutError, 14, 0xFF9C342A, false).setPadding(0, 0, 0, dp(6));
        }
        MaterialButton submit = action("Đặt hàng · " + money(total), true, () -> placeOrder(items));
        submit.setEnabled(available && deliveryAddress != null
                && (promotion != null || promoEndpointMissing && couponCode.isEmpty() && !cartHasAdvertisedOffers(items)));
        footer.addView(submit);
    }

    private boolean cartHasAdvertisedOffers(JsonArray items) {
        for (com.google.gson.JsonElement item : items) {
            String id = item.getAsJsonObject().get("id").getAsString();
            for (Product product : products) {
                if (id.equals(product.getId()) && (product.hasSale()
                        || !android.text.TextUtils.isEmpty(product.getOfferDescription()))) return true;
            }
        }
        return false;
    }

    private void couponRow() {
        LinearLayout panel = card();
        text(panel, "Mã giảm giá", 17, INK, true);
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.topMargin = dp(8);
        panel.addView(row, rowParams);
        android.widget.EditText input = new android.widget.EditText(requireContext());
        couponInput = input;
        input.setSingleLine(true);
        input.setHint("Nhập mã giảm giá");
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setTextSize(15);
        input.setPadding(dp(12), 0, dp(12), 0);
        input.setBackground(VinmarkUi.surface(requireContext(), Color.WHITE, true));
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(32)});
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setText(couponDraft);
        row.addView(input, new LinearLayout.LayoutParams(0, dp(48), 1));
        Runnable submit = () -> {
            String code = input.getText().toString().trim().toUpperCase(Locale.ROOT);
            if (code.isEmpty()) {
                input.setError("Hãy nhập mã giảm giá");
                input.requestFocus();
                return;
            }
            if (session.getVinmarkToken() == null) {
                openLogin();
                return;
            }
            androidx.core.view.WindowCompat.getInsetsController(requireActivity().getWindow(), input)
                    .hide(WindowInsetsCompat.Type.ime());
            input.clearFocus();
            input.setText(code);
            applyCoupon(code);
        };
        input.setOnEditorActionListener((view, actionId, event) -> {
            if (actionId != android.view.inputmethod.EditorInfo.IME_ACTION_DONE) return false;
            submit.run();
            return true;
        });
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(-2, dp(48));
        applyParams.setMarginStart(dp(8));
        row.addView(action("Áp dụng", true, submit), applyParams);
        if (restoreCouponFocus) {
            input.requestFocus();
            input.setSelection(Math.min(couponSelection, input.length()));
        }
        if (!couponCode.isEmpty() && promotion != null) text(panel, "Đã áp dụng " + couponCode, 14, VinmarkUi.FOREST, true);
        if (!couponCode.isEmpty()) {
            panel.addView(action("Bỏ mã", false, () -> {
                input.clearFocus();
                input.setText("");
                applyCoupon("");
            }));
        }
        if (promoRequest != null) text(panel, "Đang kiểm tra ưu đãi…", 14, MUTED, false);
        if (promoMessage != null) {
            text(panel, promoMessage, 14, VinmarkUi.ERROR, false);
            if (promotion == null && promoRequest == null && couponCode.isEmpty()) {
                panel.addView(action("Kiểm tra lại ưu đãi", false, () -> applyCoupon("")));
            }
        }
    }

    private void applyCoupon(String code) {
        couponCode = code;
        clearPromotion();
        renderKeepingPosition();
    }

    private void clearPromotion() {
        if (promoRequest != null) promoRequest.cancel();
        promoRequest = null;
        promoKey = null;
        promotion = null;
        promoMessage = null;
    }

    @Override public void onDestroyView() {
        clearPromotion();
        if (couponInput != null) couponDraft = couponInput.getText().toString();
        couponInput = null;
        super.onDestroyView();
    }

    private void renderKeepingPosition() {
        int y = scroll.getScrollY();
        render();
        scroll.post(() -> {
            if (getView() != null) scroll.scrollTo(0, y);
        });
    }

    private void requestPromotion(JsonArray items) {
        if (promoEndpointMissing) return;
        String key = items.toString() + "|" + couponCode;
        if (key.equals(promoKey)) return;
        clearPromotion();
        promoKey = key;
        JsonObject body = new JsonObject();
        body.add("items", items);
        if (!couponCode.isEmpty()) body.addProperty("coupon_code", couponCode);
        promoRequest = HomeApiClient.getCatalogApiService().promotionsQuote(
                HomeApiClient.catalogAuthorization(requireContext()), body);
        promoRequest.enqueue(new Callback<VinmarkPromotionQuote>() {
            @Override public void onResponse(Call<VinmarkPromotionQuote> call, Response<VinmarkPromotionQuote> response) {
                if (call != promoRequest || getView() == null) {
                    if (response.errorBody() != null) response.errorBody().close();
                    return;
                }
                promoRequest = null;
                if (response.isSuccessful() && response.body() != null && response.body().signature != null) {
                    promotion = response.body();
                } else {
                    promoEndpointMissing = response.code() == 404 && couponCode.isEmpty()
                            && !cartHasAdvertisedOffers(items);
                    promoMessage = orderError(response);
                    if (response.code() == 422 && !couponCode.isEmpty()) {
                        String rejected = promoMessage;
                        couponCode = "";
                        requestPromotion(items);
                        promoMessage = rejected;
                    }
                }
                if (!submitting && !completed) renderKeepingPosition();
            }

            @Override public void onFailure(Call<VinmarkPromotionQuote> call, Throwable error) {
                if (call != promoRequest || getView() == null) return;
                promoRequest = null;
                promoMessage = "Chưa kiểm tra được ưu đãi. Hãy thử lại.";
                if (!submitting && !completed) renderKeepingPosition();
            }
        });
    }

    private void addPaymentMethod(android.widget.RadioGroup group, String label, String method) {
        android.widget.RadioButton button = new android.widget.RadioButton(requireContext());
        button.setId(View.generateViewId());
        button.setText(label);
        button.setTextColor(INK);
        button.setMinHeight(dp(48));
        group.addView(button);
        if (method.equals(paymentMethod)) group.check(button.getId());
        button.setOnClickListener(view -> paymentMethod = method);
    }

    private void amountRow(LinearLayout parent, String title, String value, boolean total) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));
        parent.addView(row);
        TextView label = text(row, title, 14, INK, total);
        label.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        text(row, value, total ? 17 : 14, total ? GREEN : MUTED, total);
    }

    private void changeQuantity(String id, int quantity) {
        if (submitting) return;
        String token = session.getVinmarkToken();
        quantityErrorId = null;
        quantityError = null;
        if (onlineCart != null && token != null) {
            submitting = true;
            render();
            JsonArray items = new JsonArray();
            items.add(quantityItem(id, quantity));
            updateOnlineCart(token, "set", items, new Callback<JsonObject>() {
                @Override
                public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                    submitting = false;
                    if (getView() == null) return;
                    if (response.isSuccessful() && response.body() != null) {
                        onlineCart = response.body();
                        cart(requireContext()).edit().remove(REQUEST_ID).apply();
                        refreshCartBadge();
                        render();
                    } else {
                        showQuantityError(id);
                    }
                }

                @Override
                public void onFailure(Call<JsonObject> call, Throwable error) {
                    submitting = false;
                    if (getView() != null) showQuantityError(id);
                }
            });
            return;
        }
        SharedPreferences.Editor edit = cart(requireContext()).edit().remove(REQUEST_ID);
        if (quantity == 0) edit.remove(id);
        else edit.putInt(id, quantity);
        edit.apply();
        refreshCartBadge();
        render();
    }

    private void refreshCartBadge() {
        if (getActivity() instanceof com.project.muse_android.main.MainActivity) {
            ((com.project.muse_android.main.MainActivity) requireActivity()).refreshVinmarkCartBadge();
        }
    }

    private void placeOrder(JsonArray items) {
        if (submitting || deliveryAddress == null) return;
        String token = session.getVinmarkToken();
        if (token == null) {
            openLogin();
            return;
        }
        VinmarkPendingOrder pending = new VinmarkPendingOrder(requireContext(), session.getUserId());
        JsonObject unresolved = pending.read();
        if (unresolved != null) {
            showPendingOrder(pending, unresolved, token, "Hãy kiểm tra kết quả của lần gửi trước.");
            return;
        }

        JsonObject body = new JsonObject();
        body.addProperty("payment_method", paymentMethod);
        body.addProperty("native_transfer", "payos".equals(paymentMethod));
        body.addProperty("shipping_address_id", deliveryAddress.id);
        if (promotion != null) {
            body.addProperty("promotion_signature", promotion.signature);
            if (promotion.code != null) body.addProperty("coupon_code", promotion.code);
        }
        body.add("items", items);
        SharedPreferences guest = cart(requireContext());
        if (!pending.save(body, guest.getString(REQUEST_ID, null))) {
            checkoutError = "Chưa lưu được yêu cầu đặt hàng. Hãy thử lại.";
            render();
            return;
        }
        guest.edit().remove(REQUEST_ID).apply();
        sendOrder(pending, body, token);
    }

    private void sendOrder(VinmarkPendingOrder pending, JsonObject body, String token) {
        if (submitting) return;
        if (!token.equals(session.getVinmarkToken())) {
            loadProducts();
            return;
        }
        submitting = true;
        checkoutError = null;
        clearPage();
        boolean transfer = "payos".equals(body.get("payment_method").getAsString());
        if (transfer) {
            heading.setText("Chuyển khoản ngân hàng");
            showQrCreation();
        } else {
            showProgress("Đang gửi đơn hàng…");
        }
        MaterialButton sending = action(transfer ? "Đang tạo mã QR…" : "Đang đặt hàng…", true, () -> {});
        sending.setEnabled(false);
        footer.addView(sending);

        HomeApiClient.getCatalogApiService().placeOrder("Bearer " + token, body).enqueue(new Callback<VinmarkPayment>() {
            @Override
            public void onResponse(Call<VinmarkPayment> call, Response<VinmarkPayment> response) {
                submitting = false;
                VinmarkPayment result = response.body();
                if (response.isSuccessful() && result != null && result.id != null && result.paymentMethod != null) {
                    pending.resolve(body);
                    if (getView() != null && token.equals(session.getVinmarkToken())) showOrderResult(result, body);
                    return;
                }
                if (response.code() == 401) {
                    session.clearInvalidVinmarkSession(token);
                    if (getView() == null) return;
                    showStateAfterExpiry();
                    return;
                }
                String message = orderError(response);
                if (response.code() == 422) {
                    clearPromotion();
                    pending.resolve(body);
                    if (getView() == null || !token.equals(session.getVinmarkToken())) return;
                    checkoutError = message;
                    loadProducts();
                    return;
                }
                if (getView() != null && token.equals(session.getVinmarkToken())) {
                    showPendingOrder(pending, body, token, message);
                }
            }

            @Override
            public void onFailure(Call<VinmarkPayment> call, Throwable error) {
                submitting = false;
                if (getView() != null && token.equals(session.getVinmarkToken())) {
                    String message = com.project.network.VinmarkRead.connectionMessage(requireContext(), 0, error);
                    showPendingOrder(pending, body, token, message + " Chưa nhận được kết quả đặt hàng.");
                }
            }
        });
    }

    private void showPendingOrder(VinmarkPendingOrder pending, JsonObject body, String token, String message) {
        clearPage();
        checkout = true;
        heading.setText("Xác nhận đơn hàng");
        backButton.setVisibility(View.VISIBLE);
        showState("Kiểm tra đơn hàng", message);
        footer.addView(action("Thử lại", true, () -> sendOrder(pending, body, token)));
    }

    private void showStateAfterExpiry() {
        clearPage();
        backButton.setVisibility(View.VISIBLE);
        showState("Phiên đã hết hạn", "Đăng nhập lại bằng cùng tài khoản để kiểm tra đơn hàng.");
        footer.addView(action("Đăng nhập", true, this::openLogin));
    }

    private String orderError(Response<?> response) {
        try (okhttp3.ResponseBody error = response.errorBody()) {
            if (error != null && (response.code() == 422 || response.code() == 502)) {
                return JsonParser.parseString(error.string()).getAsJsonObject().get("message").getAsString();
            }
        } catch (Exception ignored) {
            // The server might return an error page during restart.
        }
        return "Chưa xác nhận được kết quả. Hãy thử lại.";
    }

    private void showOrderResult(VinmarkPayment result, JsonObject body) {
        completed = true;
        refreshCartBadge();
        clearPage();
        backButton.setVisibility(View.VISIBLE);
        String orderCode = "Đơn #" + result.id;
        boolean transfer = "payos".equals(result.paymentMethod);
        boolean cancelled = "cancelled".equals(result.orderStatus) || "canceled".equals(result.orderStatus);
        heading.setText(transfer ? "Thanh toán đơn hàng" : "Đơn hàng đã đặt");
        showState(cancelled ? "Đơn đã hủy" : transfer ? "Đã tạo đơn hàng" : "Đặt hàng thành công", orderCode);
        LinearLayout totals = card();
        double total = result.totalPrice == null ? submittedTotal(body) : result.totalPrice;
        amountRow(totals, "Tổng tiền", money(total), true);
        if (transfer && !cancelled) {
            footer.addView(action("Mở thanh toán", true, () -> openTransfer(result.id)));
            if (isResumed()) openTransfer(result.id);
        } else if (!cancelled && "pending".equals(result.paymentStatus)) {
            amountRow(totals, "Thanh toán", "Chưa thanh toán", false);
            amountRow(totals, "Trả khi nhận hàng", money(total), true);
        } else if ("completed".equals(result.paymentStatus)) {
            amountRow(totals, "Thanh toán", "Đã thanh toán", false);
        }
        footer.addView(action("Tiếp tục mua sắm", !transfer, this::leaveCart));
    }

    private void openTransfer(String orderId) {
        startActivity(com.project.muse_android.order.VinmarkPaymentActivity.intent(requireContext(), orderId));
    }

    private double submittedTotal(JsonObject body) {
        double total = 0;
        for (com.google.gson.JsonElement entry : body.getAsJsonArray("items")) {
            JsonObject item = entry.getAsJsonObject();
            total += item.get("price").getAsDouble() * item.get("quantity").getAsInt();
        }
        return total;
    }

    private void goBack() {
        if (submitting) return;
        if (checkout && !completed && products != null
                && new VinmarkPendingOrder(requireContext(), session.getUserId()).read() == null) {
            checkout = false;
            render();
            scroll.scrollTo(0, 0);
        } else {
            leaveCart();
        }
    }

    private void leaveCart() {
        if (getActivity() instanceof com.project.muse_android.main.MainActivity) {
            androidx.navigation.fragment.NavHostFragment.findNavController(this)
                    .navigate(com.project.muse_android.R.id.navigation_home);
        } else {
            requireActivity().finish();
        }
    }

    private void clearPage() {
        restoreCouponFocus = couponInput != null && couponInput.hasFocus();
        if (couponInput != null) {
            couponDraft = couponInput.getText().toString();
            couponSelection = Math.max(0, couponInput.getSelectionStart());
            couponInput = null;
        }
        content.setContentDescription(null);
        content.setGravity(Gravity.TOP);
        content.removeAllViews();
        footer.removeAllViews();
    }

    private void showQuantityError(String id) {
        quantityErrorId = id;
        quantityError = "Chưa cập nhật được số lượng. Hãy thử lại.";
        render();
    }

    private void productRow(LinearLayout parent, Product product, int quantity, boolean inStock) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(8));
        parent.addView(row);
        ImageView image = new ImageView(requireContext());
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackgroundColor(Color.WHITE);
        image.setImageResource(com.project.muse_android.R.drawable.ic_vinmark_image);
        image.setPadding(dp(4), dp(4), dp(4), dp(4));
        row.addView(image, new LinearLayout.LayoutParams(dp(64), dp(64)));
        if (product.getImages() != null && !product.getImages().isEmpty()) {
            Glide.with(requireContext()).load(product.getImages().get(0).getUrl())
                    .fitCenter().placeholder(com.project.muse_android.R.drawable.ic_vinmark_image)
                    .error(com.project.muse_android.R.drawable.ic_vinmark_image).into(image);
        }
        LinearLayout details = column();
        details.setPadding(dp(12), 0, 0, 0);
        row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        TextView name = text(details, product.getName(), 16, INK, true);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        String unit = product.getUnit();
        if (product.hasSale()) {
            TextView original = text(details, money(product.getPrice()), 13, MUTED, false);
            original.setPaintFlags(original.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
        }
        text(details, money(product.getSaleUnitPrice()) + (unit == null || unit.isEmpty() ? "" : " / " + unit),
                14, MUTED, false);
        String subtotal = money(product.getSaleUnitPrice() * quantity);
        text(details, checkout ? "SL " + quantity + " · " + subtotal : subtotal, 15, GREEN, true);
        if (!inStock) text(details, "Chỉ còn " + product.getStock(), 14, 0xFF9C342A, true);
    }

    private void showState(String title, String message) {
        LinearLayout panel = card();
        text(panel, title, 22, INK, true);
        text(panel, message, 15, MUTED, false);
    }

    private void showProgress(String message) {
        if (!submitting) {
            for (int height : new int[]{64, 96, 72}) {
                LinearLayout panel = card();
                View placeholder = new View(requireContext());
                placeholder.setBackgroundColor(0xFFE8EEE4);
                panel.addView(placeholder, new LinearLayout.LayoutParams(-1, dp(height)));
            }
            content.setContentDescription(message);
            return;
        }
        LinearLayout panel = card();
        ProgressBar progress = new ProgressBar(requireContext());
        progress.setIndeterminateTintList(ColorStateList.valueOf(GREEN));
        panel.addView(progress, new LinearLayout.LayoutParams(dp(32), dp(32)));
        text(panel, message, 15, MUTED, false);
    }

    private void showQrCreation() {
        LinearLayout panel = card();
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = text(panel, "Đang tạo mã chuyển khoản", 18, INK, true);
        title.setGravity(Gravity.CENTER);
        title.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        TextView hint = text(panel, "Mã QR sẽ hiện ngay trong app.", 14, MUTED, false);
        hint.setGravity(Gravity.CENTER);
        android.widget.FrameLayout placeholder = new android.widget.FrameLayout(requireContext());
        placeholder.setBackgroundColor(0xFFE8EEE4);
        ProgressBar progress = new ProgressBar(requireContext());
        progress.setIndeterminateTintList(ColorStateList.valueOf(GREEN));
        placeholder.addView(progress, new android.widget.FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(168));
        params.topMargin = dp(12);
        panel.addView(placeholder, params);
    }

    private LinearLayout card() {
        MaterialCardView card = new MaterialCardView(requireContext());
        card.setCardBackgroundColor(Color.WHITE);
        card.setCardElevation(0);
        card.setRadius(dp(16));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(VinmarkUi.LINE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        content.addView(card, params);
        LinearLayout panel = column();
        panel.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.addView(panel);
        return panel;
    }

    private LinearLayout column() {
        LinearLayout column = new LinearLayout(requireContext());
        column.setOrientation(LinearLayout.VERTICAL);
        return column;
    }

    private TextView text(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView text = new TextView(requireContext());
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        if (bold) text.setTypeface(null, Typeface.BOLD);
        parent.addView(text);
        return text;
    }

    private MaterialButton action(String value, boolean primary, Runnable listener) {
        MaterialButton button = new MaterialButton(requireContext(), null, primary
                ? com.google.android.material.R.attr.materialButtonStyle
                : com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(value);
        button.setAllCaps(false);
        button.setCornerRadius(dp(VinmarkUi.RADIUS));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setStrokeColor(ColorStateList.valueOf(VinmarkUi.LINE));
        button.setMinHeight(dp(48));
        if (primary) {
            button.setBackgroundTintList(new ColorStateList(
                    new int[][] {new int[] {-android.R.attr.state_enabled}, new int[0]},
                    new int[] {0xFF718377, GREEN}));
            button.setTextColor(Color.WHITE);
        } else {
            button.setTextColor(new ColorStateList(
                    new int[][] {new int[] {-android.R.attr.state_enabled}, new int[0]},
                    new int[] {0xFF78847C, GREEN}));
        }
        button.setOnClickListener(view -> {
            if (!submitting) listener.run();
        });
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    static JsonObject quantityItem(String id, int quantity) {
        JsonObject item = new JsonObject();
        item.addProperty("id", id);
        item.addProperty("quantity", quantity);
        return item;
    }

    static void updateOnlineCart(String token, String mode, JsonArray items, Callback<JsonObject> callback) {
        JsonObject body = new JsonObject();
        body.addProperty("mode", mode);
        body.add("items", items);
        HomeApiClient.getCatalogApiService().updateCart("Bearer " + token, body).enqueue(callback);
    }

    private String money(double value) {
        return NumberFormat.getCurrencyInstance(new Locale("vi", "VN")).format(value);
    }
}






