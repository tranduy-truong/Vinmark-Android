package com.project.utils;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.project.models.Notification;
import java.util.ArrayList;
import java.util.List;

public class SessionManager {
    private final SharedPreferences prefs;

    private static final String KEY_TOKEN = "user_token";
    private static final String KEY_VINMARK_TOKEN = "vinmark_token";

    private static final String KEY_SECURE_VINMARK_TOKEN = "vinmark_token_encrypted";
    private static final String VINMARK_KEY_ALIAS = "vinmark_session_key";
    private static String activeVinmarkToken;
    private static boolean vinmarkTokenLoaded;

    public String getVinmarkToken() {
        synchronized (SessionManager.class) {
            if (!vinmarkTokenLoaded) {
                activeVinmarkToken = readRememberedVinmarkToken();
                vinmarkTokenLoaded = true;
            }
            return activeVinmarkToken;
        }
    }

    private String readRememberedVinmarkToken() {
        String value = prefs.getString(KEY_SECURE_VINMARK_TOKEN, null);
        if (value == null) return null;
        try {
            String[] parts = value.split(":", 2);
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.DECRYPT_MODE, vinmarkKey(),
                    new javax.crypto.spec.GCMParameterSpec(128, android.util.Base64.decode(parts[0], 0)));
            return new String(cipher.doFinal(android.util.Base64.decode(parts[1], 0)),
                    java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception error) {
            android.util.Log.w("VinmarkSession", "Không đọc được phiên đã lưu", error);
            return null;
        }
    }

    public boolean saveVinmarkToken(String token, boolean remember) {
        synchronized (SessionManager.class) {
            return storeVinmarkToken(token, remember);
        }
    }

    private boolean storeVinmarkToken(String token, boolean remember) {
        vinmarkTokenLoaded = true;
        activeVinmarkToken = token;
        prefs.edit().remove(KEY_VINMARK_TOKEN).remove(KEY_SECURE_VINMARK_TOKEN).apply();
        if (!remember || token == null) return true;
        try {
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, vinmarkKey());
            String value = android.util.Base64.encodeToString(cipher.getIV(), android.util.Base64.NO_WRAP)
                    + ":" + android.util.Base64.encodeToString(cipher.doFinal(
                            token.getBytes(java.nio.charset.StandardCharsets.UTF_8)), android.util.Base64.NO_WRAP);
            prefs.edit().putString(KEY_SECURE_VINMARK_TOKEN, value).apply();
            return true;
        } catch (Exception error) {
            return false;
        }
    }

    public boolean clearInvalidVinmarkSession(String sentToken) {
        synchronized (SessionManager.class) {
            if (sentToken == null || !sentToken.equals(getVinmarkToken())) return false;
            clearSession();
            return true;
        }
    }

    private javax.crypto.SecretKey vinmarkKey() throws Exception {
        java.security.KeyStore store = java.security.KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key key = store.getKey(VINMARK_KEY_ALIAS, null);
        if (key instanceof javax.crypto.SecretKey) return (javax.crypto.SecretKey) key;
        javax.crypto.KeyGenerator generator = javax.crypto.KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(VINMARK_KEY_ALIAS,
                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT
                        | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return generator.generateKey();
    }
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_NAME = "user_name";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_IS_LOGGED_IN = "is_logged_in";
    private static final String KEY_PROFILE_COMPLETED = "profile_completed";
    private static final String KEY_SHOULD_SHOW_OFFER = "should_show_offer";
    private static final String KEY_GUEST_ID = "guest_id";
    private static final String KEY_USER_CODE = "user_code";

    private final Context context;

    public SessionManager(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences("MUSE_PREFS", Context.MODE_PRIVATE);
    }

    public void saveUserCode(String code) {
        prefs.edit().putString(KEY_USER_CODE, code).apply();
    }

    public String getUserCode() {
        return prefs.getString(KEY_USER_CODE, null);
    }

    public String getGuestId() {
        String guestId = prefs.getString(KEY_GUEST_ID, null);
        if (guestId == null) {
            guestId = "GUEST_" + java.util.UUID.randomUUID().toString();
            prefs.edit().putString(KEY_GUEST_ID, guestId).apply();
        }
        return guestId;
    }

    public void saveToken(String token) {
        prefs.edit().putString(KEY_TOKEN, token).apply();
    }

    public String getToken() {
        return prefs.getString(KEY_TOKEN, null);
    }

    public void saveUser(String userId, String name, String email) {
        prefs.edit()
                .putString(KEY_USER_ID, userId)
                .putString(KEY_USER_NAME, name)
                .putString(KEY_USER_EMAIL, email)
                .putBoolean(KEY_IS_LOGGED_IN, true)
                .apply();
    }

    private static final String KEY_USER_AVATAR = "user_avatar";

    private static final String KEY_IS_FIRST_LAUNCH = "is_first_launch";

    public String getUserId() {
        return prefs.getString(KEY_USER_ID, null);
    }

    public String getUserName() {
        return prefs.getString(KEY_USER_NAME, null);
    }

    public String getUserEmail() {
        return prefs.getString(KEY_USER_EMAIL, null);
    }

    public void saveAvatar(String userId, String avatarBase64) {
        if (userId != null) {
            prefs.edit().putString("user_avatar_" + userId, avatarBase64).apply();
        }
    }

    public String getAvatar(String userId) {
        if (userId == null) return null;
        return prefs.getString("user_avatar_" + userId, null);
    }

    public boolean isFirstLaunch() {
        return prefs.getBoolean(KEY_IS_FIRST_LAUNCH, true);
    }

    public void setFirstLaunch(boolean isFirstLaunch) {
        prefs.edit().putBoolean(KEY_IS_FIRST_LAUNCH, isFirstLaunch).apply();
    }

    private static final String KEY_DONT_SHOW_OFFER_AGAIN = "dont_show_offer_again";

    public boolean isDontShowOfferAgain() {
        return prefs.getBoolean(KEY_DONT_SHOW_OFFER_AGAIN, false);
    }

    public void setDontShowOfferAgain(boolean dontShow) {
        prefs.edit().putBoolean(KEY_DONT_SHOW_OFFER_AGAIN, dontShow).apply();
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    public void saveProfileCompleted(boolean completed) {
        prefs.edit().putBoolean(KEY_PROFILE_COMPLETED, completed).apply();
    }

    public boolean isProfileCompleted() {
        return prefs.getBoolean(KEY_PROFILE_COMPLETED, false);
    }

    public void saveNewRegisterFlag(boolean flag) {
        prefs.edit().putBoolean("is_new_register", flag).apply();
    }

    public boolean isNewRegister() {
        return prefs.getBoolean("is_new_register", false);
    }

    public void setShouldShowOffer(boolean shouldShow) {
        prefs.edit().putBoolean(KEY_SHOULD_SHOW_OFFER, shouldShow).apply();
    }

    public boolean shouldShowOffer() {
        return prefs.getBoolean(KEY_SHOULD_SHOW_OFFER, false);
    }

    public void clearSession() {
        synchronized (SessionManager.class) {
            clearStoredSession();
        }
    }

    private void clearStoredSession() {
        vinmarkTokenLoaded = true;
        activeVinmarkToken = null;
        prefs.edit()
                .remove(KEY_TOKEN)
                .remove(KEY_VINMARK_TOKEN)
                .remove(KEY_SECURE_VINMARK_TOKEN)
                .remove("user_avatar_" + getUserId())
                .remove(KEY_USER_ID)
                .remove(KEY_USER_NAME)
                .remove(KEY_USER_EMAIL)
                .remove(KEY_USER_CODE)
                .remove(KEY_PROFILE_COMPLETED)
                .putBoolean(KEY_IS_LOGGED_IN, false)
                .apply();
        if (context != null) {
            context.getSharedPreferences("AI_PREFS", Context.MODE_PRIVATE).edit().clear().apply();
        }
    }

    public void addLocalNotification(Notification notification) {
        String userId = getUserId();
        String key = userId != null ? "local_notifications_" + userId : "local_notifications_guest";
        List<Notification> list = getLocalNotifications();
        list.add(0, notification);
        String json = new Gson().toJson(list);
        prefs.edit().putString(key, json).apply();
    }

    public List<Notification> getLocalNotifications() {
        String userId = getUserId();
        String key = userId != null ? "local_notifications_" + userId : "local_notifications_guest";
        String json = prefs.getString(key, null);
        if (json == null) return new ArrayList<>();
        return new Gson().fromJson(json, new TypeToken<List<Notification>>(){}.getType());
    }
}
