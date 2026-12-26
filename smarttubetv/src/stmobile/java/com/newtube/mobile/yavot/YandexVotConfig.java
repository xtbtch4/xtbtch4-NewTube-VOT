package com.newtube.mobile.yavot;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

/**
 * Local YaVoT configuration. OAuth credentials are stored only in app-private preferences;
 * no token is bundled in the APK and no third-party proxy is enabled by default.
 */
public final class YandexVotConfig {
    // Settings are stored locally; the OAuth secret is never bundled in the APK.
    private static final String PREFS = "yavot";
    private static final String KEY_TOKEN = "oauth_token";
    private static final String KEY_LANGUAGE = "target_language";
    private static final String KEY_ENABLED = "enabled";
    private YandexVotConfig() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    public static void setOAuthToken(Context context, String token) {
        prefs(context).edit().putString(KEY_TOKEN, token == null ? "" : token.trim()).apply();
    }
    public static String getOAuthToken(Context context) {
        return prefs(context).getString(KEY_TOKEN, "");
    }
    public static boolean hasOAuthToken(Context context) {
        return !TextUtils.isEmpty(getOAuthToken(context));
    }
    public static void setTargetLanguage(Context context, String language) {
        prefs(context).edit().putString(KEY_LANGUAGE, TextUtils.isEmpty(language) ? "ru" : language).apply();
    }
    public static String getTargetLanguage(Context context) {
        return prefs(context).getString(KEY_LANGUAGE, "ru");
    }
    public static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }
    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, true);
    }
}
