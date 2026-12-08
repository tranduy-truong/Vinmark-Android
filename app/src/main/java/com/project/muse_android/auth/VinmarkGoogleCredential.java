package com.project.muse_android.auth;

import android.app.Activity;
import android.os.CancellationSignal;
import android.util.Log;

import androidx.core.content.ContextCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException;
import com.project.muse_android.BuildConfig;

import java.util.function.Consumer;

public final class VinmarkGoogleCredential {
    private VinmarkGoogleCredential() {}

    public static void request(Activity activity, CancellationSignal cancellation,
                               Consumer<String> onToken, Consumer<String> onError) {
        String clientId = BuildConfig.VINMARK_GOOGLE_CLIENT_ID;
        if (clientId.isEmpty()) {
            onError.accept("Đăng nhập Google chưa được bật.");
            return;
        }
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(new GetSignInWithGoogleOption.Builder(clientId).build())
                .build();
        CredentialManager.create(activity).getCredentialAsync(activity, request, cancellation,
                ContextCompat.getMainExecutor(activity),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override public void onResult(GetCredentialResponse result) {
                        if (cancellation.isCanceled()) return;
                        Credential credential = result.getCredential();
                        if (!(credential instanceof CustomCredential)
                                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
                            onError.accept("Google chưa trả về thông tin đăng nhập hợp lệ.");
                            return;
                        }
                        String token;
                        try {
                            token = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
                        } catch (Exception error) {
                            if (!(error instanceof GoogleIdTokenParsingException) && !(error instanceof IllegalArgumentException)) {
                                throw new IllegalStateException(error);
                            }
                            onError.accept("Google chưa trả về thông tin đăng nhập hợp lệ.");
                            return;
                        }
                        onToken.accept(token);
                    }

                    @Override public void onError(GetCredentialException error) {
                        if (cancellation.isCanceled()) return;
                        String detail = error.getMessage();
                        boolean configurationRejected = detail != null && detail.contains("28444");
                        Log.w("VinmarkGoogle", "Credential Manager: " + error.getType()
                                + (configurationRejected ? " (28444)" : ""));
                        if (configurationRejected) {
                            onError.accept("Google chưa chấp nhận cấu hình đăng nhập (mã 28444).");
                        } else if (error instanceof GetCredentialCancellationException) {
                            onError.accept("Đăng nhập Google chưa hoàn tất. Bạn có thể thử lại.");
                        } else {
                            onError.accept("Chưa đăng nhập được bằng Google. Hãy thử lại hoặc dùng email.");
                        }
                    }
                });
    }
}
