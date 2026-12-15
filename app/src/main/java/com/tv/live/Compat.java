package com.tv.live;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.cert.X509Certificate;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * 兼容模式：跳过 https 证书校验。
 * 老电视 / 盒子的系统根证书库往往很旧，握手会直接被拒（表现为 NETWORK_CONNECTION_FAILED）。
 */
public class Compat {

    private static final String PREF = "tv_live_prefs";
    private static final String KEY = "compat_tls";

    public static boolean isEnabled(Context c) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY, true);
    }

    public static void setEnabled(Context c, boolean enabled) {
        SharedPreferences sp = c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        sp.edit().putBoolean(KEY, enabled).apply();
    }

    public static void applyIfEnabled(Context c) {
        if (isEnabled(c)) apply();
    }

    public static void apply() {
        try {
            TrustManager[] trustAll = new TrustManager[]{new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            }};
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAll, new java.security.SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(sc.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier(new HostnameVerifier() {
                @Override
                public boolean verify(String hostname, SSLSession session) {
                    return true;
                }
            });
        } catch (Exception ignored) {
        }
    }
}
