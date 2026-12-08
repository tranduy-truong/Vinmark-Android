package com.project.network;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.Handler;
import android.os.Looper;

import java.io.EOFException;
import java.io.InterruptedIOException;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** A short series of attempts for an explicitly selected, read-only API call. */
public final class VinmarkRead<T> implements Callback<T> {
    private static final long[] RETRY_DELAY_MS = {1200, 3000};
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Callback<T> callback;
    private Call<T> call;
    private int retries;
    private boolean cancelled;
    private final Runnable retry = this::enqueue;

    public VinmarkRead(Call<T> call, Callback<T> callback) {
        this.call = call;
        this.callback = callback;
        enqueue();
    }

    private void enqueue() {
        call.timeout().timeout(15, TimeUnit.SECONDS);
        call.enqueue(this);
    }

    @Override public void onResponse(Call<T> sent, Response<T> response) {
        if (cancelled) {
            closeError(response);
            return;
        }
        if (canRetryStatus(response.code()) && scheduleRetry()) {
            closeError(response);
            return;
        }
        callback.onResponse(sent, response);
    }

    @Override public void onFailure(Call<T> sent, Throwable error) {
        if (cancelled) return;
        if (isTemporary(error) && scheduleRetry()) return;
        callback.onFailure(sent, error);
    }

    public void cancel() {
        cancelled = true;
        handler.removeCallbacks(retry);
        call.cancel();
    }

    private boolean scheduleRetry() {
        if (retries == RETRY_DELAY_MS.length) return false;
        call = call.clone();
        handler.postDelayed(retry, RETRY_DELAY_MS[retries++]);
        return true;
    }

    private static void closeError(Response<?> response) {
        ResponseBody body = response.errorBody();
        if (body != null) body.close();
    }

    static boolean canRetryStatus(int status) {
        return status == 408 || status == 500 || status == 502 || status == 503 || status == 504;
    }

    static boolean isTemporary(Throwable error) {
        return error instanceof UnknownHostException || error instanceof SocketException
                || error instanceof InterruptedIOException || error instanceof EOFException;
    }

    public static String connectionMessage(Context context, int status, Throwable error) {
        ConnectivityManager network = context.getSystemService(ConnectivityManager.class);
        if (error != null && network != null && network.getActiveNetwork() == null) {
            return "Không có kết nối mạng.";
        }
        if (status == 408 || status == 504 || error instanceof InterruptedIOException) {
            return "Máy chủ phản hồi chậm.";
        }
        if (canRetryStatus(status) || status == 429) {
            return "Máy chủ đang bận.";
        }
        return "Chưa kết nối được với Vinmark.";
    }
}
