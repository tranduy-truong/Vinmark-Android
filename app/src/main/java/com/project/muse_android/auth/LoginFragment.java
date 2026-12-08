package com.project.muse_android.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.project.muse_android.R;
import com.project.muse_android.databinding.LoginScreenBinding;
import com.project.muse_android.profile.ProfileActivity;
import com.project.muse_android.dialog.SuccessDialog;
import com.project.network.ApiClient;
import com.project.network.HomeApiClient;
import com.project.models.LoginRequest;
import com.project.models.LoginResponse;

import android.app.Activity;
import android.os.CancellationSignal;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.project.models.GoogleLoginRequest;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginFragment extends Fragment {

    private LoginScreenBinding binding;

    private GoogleSignInClient googleSignInClient;
    private CancellationSignal googleRequest;
    private final ActivityResultLauncher<Intent> googleSignInLauncher = registerForActivityResult(
        new ActivityResultContracts.StartActivityForResult(),
        result -> {
            if (binding == null || !isAdded()) return;
            binding.btnGoogleLogin.setEnabled(true);
            if (result.getData() != null) {
                Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(result.getData());
                handleGoogleSignInResult(task);
            } else {
                showLoginError("Google chưa trả về tài khoản. Hãy thử lại và chọn tài khoản để tiếp tục.");
            }
        }
);
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = LoginScreenBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Fix header overlapping status bar
        com.project.utils.ViewUtils.applySystemBarsPadding(binding.getRoot(), true, false);

        String clientId = com.project.muse_android.BuildConfig.VINMARK_GOOGLE_CLIENT_ID;
        // Khởi tạo Google Sign-In
        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(clientId.isEmpty()
                        ? "626423207611-nql9ucopgltr5r7l4sbrqt1fc6ig0eop.apps.googleusercontent.com" : clientId)
                .requestEmail()
                .build();
        googleSignInClient = GoogleSignIn.getClient(requireActivity(), gso);



        binding.btnGoogleLogin.setOnClickListener(v -> {
            binding.loginError.setVisibility(View.GONE);
            binding.btnGoogleLogin.setEnabled(false);
            if (HomeApiClient.usesVinmarkCatalog()) {
                requestGoogleCredential();
            } else {
                googleSignInLauncher.launch(googleSignInClient.getSignInIntent());
            }
        });


        binding.btnLogin.setOnClickListener(v -> {
            binding.loginError.setVisibility(View.GONE);
            String email = binding.etEmail.getText().toString().trim();
            String password = binding.etPassword.getText().toString();
            if (email.isEmpty() || password.isEmpty()) {
                if (email.isEmpty()) binding.etEmail.setError("Nhập email");
                if (password.isEmpty()) binding.etPassword.setError("Nhập mật khẩu");
            } else {
                loginUser(email, password);
            }
        });

        binding.tvForgotPassword.setOnClickListener(v -> {
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.auth_container, new ForgotPasswordFragment())
                    .addToBackStack(null)
                    .commit();
        });

        binding.tvRegister.setOnClickListener(v -> {
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.auth_container, new RegisterFragment())
                    .addToBackStack(null)
                    .commit();
        });

        boolean vinmark = HomeApiClient.usesVinmarkCatalog();
        binding.btnGoogleLogin.setVisibility(vinmark ? View.GONE : View.VISIBLE);
        binding.rememberLogin.setVisibility(vinmark ? View.VISIBLE : View.GONE);
        if (vinmark) {
            binding.btnGoogleLogin.setVisibility(clientId.isEmpty() ? View.GONE : View.VISIBLE);
            binding.tvForgotPassword.setOnClickListener(v -> openVinmarkPage("forgot-password"));
        }
    }

    private void openVinmarkPage(String page) {
        Intent intent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(
                com.project.muse_android.BuildConfig.CATALOG_BASE_URL + page));
        try {
            startActivity(intent);
        } catch (android.content.ActivityNotFoundException error) {
            Toast.makeText(requireContext(), "Không tìm thấy trình duyệt", Toast.LENGTH_SHORT).show();
        }
    }

    private void loginUser(String email, String password) {
        LoginRequest request = new LoginRequest(email.trim(), password);
        boolean vinmark = HomeApiClient.usesVinmarkCatalog();
        Call<LoginResponse> login = vinmark ? HomeApiClient.getCatalogApiService().login(request)
                : ApiClient.INSTANCE.getInstance().login(request);
        boolean remember = binding.rememberLogin.isChecked();
        binding.btnLogin.setEnabled(false);
        CharSequence loginLabel = binding.btnLogin.getText();
        binding.loginError.setVisibility(View.GONE);
        if (vinmark) binding.btnLogin.setText("Đang kết nối…");
        login.enqueue(new Callback<LoginResponse>() {
            @Override
            public void onResponse(Call<LoginResponse> call, Response<LoginResponse> response) {
                if (!isAdded() || binding == null) return;
                binding.btnLogin.setEnabled(true);
                binding.btnLogin.setText(loginLabel);
                binding.btnLogin.setEnabled(true);
                if (response.isSuccessful() && response.body() != null) {
                    LoginResponse loginResponse = response.body();
                    com.project.utils.SessionManager sessionManager = new com.project.utils.SessionManager(requireContext());
                    if (vinmark) {
                        sessionManager.clearSession();
                        if (!sessionManager.saveVinmarkToken(loginResponse.getToken(), remember)) {
                            Toast.makeText(requireContext(), "Chỉ duy trì phiên trong lần mở app này.", Toast.LENGTH_LONG).show();
                        }
                        sessionManager.setFirstLaunch(false);
                    } else {
                        sessionManager.saveToken(loginResponse.getToken());
                    }
                    sessionManager.saveUser(loginResponse.get_id(), loginResponse.getName(), loginResponse.getEmail());

                    // Merge Guest Cart to User Cart on Server
                    if (vinmark) {
                        completeVinmarkLogin();
                        return;
                    }
                    if (!vinmark) {
                        com.project.utils.CartManager.getInstance(requireContext()).mergeGuestCart(loginResponse.get_id());
                    }

                    SuccessDialog dialog = SuccessDialog.newInstance("Đăng nhập thành công!");
                    dialog.setOnCloseListener(() -> {
                        Intent intent = new Intent(getActivity(), com.project.muse_android.main.MainActivity.class);
                        intent.putExtra("open_home", true);
                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(intent);
                        if (getActivity() != null) {
                            getActivity().finish();
                        }
                    });
                    dialog.show(getParentFragmentManager(), "SuccessDialog");
                } else {
                    if (vinmark && response.code() == 401) {
                        showLoginError("Email hoặc mật khẩu Vinmark không hợp lệ.");
                    } else if (vinmark && (response.code() >= 500 || response.code() == 408 || response.code() == 429)) {
                        showLoginError(com.project.network.VinmarkRead.connectionMessage(requireContext(), response.code(), null)
                                + " Hãy thử lại.");
                    } else {
                        showLoginError("Đăng nhập thất bại. Hãy thử lại.");
                    }
                }
            }

            @Override
            public void onFailure(Call<LoginResponse> call, Throwable t) {
                if (!isAdded() || binding == null) return;
                binding.btnLogin.setEnabled(true);
                binding.btnLogin.setText(loginLabel);
                showLoginError(vinmark
                        ? com.project.network.VinmarkRead.connectionMessage(requireContext(), 0, t) + " Hãy thử lại."
                        : "Không kết nối được với máy chủ. Hãy thử lại.");
            }
        });
    }

    private void completeVinmarkLogin() {
        Activity activity = requireActivity();
        boolean checkout = activity.getIntent().getBooleanExtra("from_checkout", false);
        if (!checkout) {
            Intent destination = new Intent(activity, com.project.muse_android.main.MainActivity.class);
            String target = activity.getIntent().getBooleanExtra("from_profile", false)
                    ? "select_profile" : "open_home";
            destination.putExtra(target, true);
            destination.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(destination);
        }
        Toast.makeText(activity.getApplicationContext(), "✓ Đăng nhập thành công", Toast.LENGTH_SHORT).show();
        activity.finish();
    }

    private void showLoginError(String message) {
        if (binding == null) return;
        binding.loginError.setText(message);
        binding.loginError.setVisibility(View.VISIBLE);
    }

    private void requestGoogleCredential() {
        googleRequest = new CancellationSignal();
        VinmarkGoogleCredential.request(requireActivity(), googleRequest,
                token -> signInVinmarkWithGoogle(new GoogleLoginRequest(token)),
                message -> {
                    if (binding == null || !isAdded()) return;
                    binding.btnGoogleLogin.setEnabled(true);
                    showLoginError(message);
                });
    }

    private void signInVinmarkWithGoogle(GoogleLoginRequest request) {
        if (!isAdded() || binding == null) return;
        boolean remember = binding.rememberLogin.isChecked();
        binding.btnGoogleLogin.setEnabled(false);
        HomeApiClient.getCatalogApiService().googleSignIn(request).enqueue(new Callback<LoginResponse>() {
            @Override public void onResponse(Call<LoginResponse> call, Response<LoginResponse> response) {
                if (!isAdded() || binding == null) return;
                binding.btnGoogleLogin.setEnabled(true);
                LoginResponse result = response.body();
                if (!response.isSuccessful() || result == null || result.getToken() == null) {
                    showLoginError(response.code() == 403
                            ? "Email này đã có tài khoản Vinmark. Hãy đăng nhập bằng mật khẩu hoặc dùng Quên mật khẩu."
                            : "Chưa đăng nhập được bằng Google. Hãy thử lại.");
                    return;
                }
                com.project.utils.SessionManager session = new com.project.utils.SessionManager(requireContext());
                session.clearSession();
                session.saveVinmarkToken(result.getToken(), remember);
                session.saveUser(result.get_id(), result.getName(), result.getEmail());
                session.setFirstLaunch(false);
                completeVinmarkLogin();
            }

            @Override public void onFailure(Call<LoginResponse> call, Throwable error) {
                if (!isAdded() || binding == null) return;
                binding.btnGoogleLogin.setEnabled(true);
                showLoginError("Không kết nối được với Vinmark. Hãy thử lại.");
            }
        });
    }

    private void handleGoogleSignInResult(Task<GoogleSignInAccount> completedTask) {
        try {
            GoogleSignInAccount account = completedTask.getResult(ApiException.class);
            String idToken = account.getIdToken();
            if (idToken != null) {
                loginWithGoogle(idToken);
            } else {
                Toast.makeText(getContext(), "Không lấy được Token từ Google", Toast.LENGTH_SHORT).show();
            }
        } catch (ApiException e) {
            int status = e.getStatusCode();
            android.util.Log.w("VinmarkGoogle", "Google Sign-In status=" + status);
            showLoginError(status == 12501 ? "Đăng nhập Google đã dừng. Bạn có thể thử lại."
                    : "Google chưa xác thực được tài khoản (mã " + status + ").");
        }
    }

    private void loginWithGoogle(String idToken) {
        GoogleLoginRequest request = new GoogleLoginRequest(idToken);
        if (HomeApiClient.usesVinmarkCatalog()) {
            signInVinmarkWithGoogle(request);
            return;
        }
        ApiClient.INSTANCE.getInstance().googleLogin(request).enqueue(new Callback<LoginResponse>() {
            @Override
            public void onResponse(Call<LoginResponse> call, Response<LoginResponse> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    LoginResponse loginResponse = response.body();
                    com.project.utils.SessionManager sessionManager = new com.project.utils.SessionManager(requireContext());
                    sessionManager.saveToken(loginResponse.getToken());
                    sessionManager.saveUser(loginResponse.get_id(), loginResponse.getName(), loginResponse.getEmail());

                    // Merge Guest Cart to User Cart on Server
                    com.project.utils.CartManager.getInstance(requireContext()).mergeGuestCart(loginResponse.get_id());

                    SuccessDialog dialog = SuccessDialog.newInstance("Đăng nhập bằng Google thành công!");
                    dialog.setOnCloseListener(() -> {
                        Intent intent = new Intent(getActivity(), com.project.muse_android.main.MainActivity.class);
                        intent.putExtra("open_home", true);
                        intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        startActivity(intent);
                        if (getActivity() != null) {
                            getActivity().finish();
                        }
                    });
                    dialog.show(getParentFragmentManager(), "SuccessDialog");
                } else {
                    Toast.makeText(getContext(), "Đăng nhập Google thất bại: " + response.message(), Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<LoginResponse> call, Throwable t) {
                if (!isAdded()) return;
                showLoginError("Không kết nối được với máy chủ. Hãy thử lại.");
            }
        });
    }

    @Override
    public void onDestroyView() {
        if (googleRequest != null) googleRequest.cancel();
        googleRequest = null;
        super.onDestroyView();
        binding = null;
    }
}
