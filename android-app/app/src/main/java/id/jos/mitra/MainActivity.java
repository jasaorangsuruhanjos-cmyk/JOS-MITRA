package id.jos.mitra;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import androidx.core.app.NotificationManagerCompat;
import com.google.firebase.messaging.FirebaseMessaging;
import org.json.JSONObject;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String HOME = "https://mitra.jasaorangsuruhan.my.id/";
    private static final String HOST = "mitra.jasaorangsuruhan.my.id";
    private static final int FILE_CHOOSER_REQUEST = 4102;
    private static final int LOCATION_REQUEST = 4103;
    private static final int NOTIFICATION_PERMISSION_REQUEST = 4104;
    private static final String ORDER_NOTIFICATION_CHANNEL_ID = "jos_mitra_orders_v7";
    private static final String GENERAL_NOTIFICATION_CHANNEL_ID = "jos_mitra_general_v1";
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private WebView webView;
    private ProgressBar progress;
    private ValueCallback<Uri[]> pendingFileCallback;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(11, 93, 53));
        getWindow().setNavigationBarColor(android.graphics.Color.BLACK);
        createNotificationChannel();
        FrameLayout root = new FrameLayout(this);
        webView = new WebView(this);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        root.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(progress, new FrameLayout.LayoutParams(-1, dp(3)));
        setContentView(root);

        WebSettings settings = webView.getSettings();
        // Penanda khusus agar popup unduh APK hanya tampil di website Chrome, bukan di APK native.
        String existingUserAgent = settings.getUserAgentString();
        if (existingUserAgent == null || !existingUserAgent.contains("JOSMitraApp")) {
            settings.setUserAgentString((existingUserAgent == null ? "" : existingUserAgent) + " JOSMitraApp");
        }
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setGeolocationEnabled(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        // APK: always request the latest Mitra portal instead of an old WebView cache.
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        webView.clearCache(true);

        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                Uri uri = Uri.parse(url);
                String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
                if ("https".equalsIgnoreCase(uri.getScheme()) &&
                    (HOST.equals(host) || host.endsWith(".jasaorangsuruhan.my.id"))) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "Tidak ada aplikasi untuk membuka tautan ini", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progress.setVisibility(View.VISIBLE);
            }
            @Override public void onPageFinished(WebView view, String url) {
                progress.setProgress(100);
                progress.setVisibility(View.GONE);
                // Remove this APK's stale service-worker/cache copy once, then reload from production.
                if (url != null && !url.contains("jos_apk_refresh=7")) {
                    view.evaluateJavascript("(async function(){try{if('serviceWorker' in navigator){const regs=await navigator.serviceWorker.getRegistrations();await Promise.all(regs.map(r=>r.unregister()));}if(window.caches){const keys=await caches.keys();await Promise.all(keys.map(k=>caches.delete(k)));}}catch(e){}const u=new URL(location.href);u.searchParams.set('jos_apk_refresh','7');location.replace(u.toString());})();", null);
                } else if (url != null && url.contains("jos_apk_refresh=7")) {
                    view.evaluateJavascript("(function(){const u=new URL(location.href);u.searchParams.delete('jos_apk_refresh');history.replaceState(null,'',u.pathname+u.search+u.hash);})();", null);
                }
            }
        });
        webView.addJavascriptInterface(new JosAndroidBridge(), "JOSAndroid");
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int value) {
                progress.setProgress(value);
                progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (pendingFileCallback != null) pendingFileCallback.onReceiveValue(null);
                pendingFileCallback = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("image/*");
                pick.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, false);
                try {
                    startActivityForResult(Intent.createChooser(pick, "Pilih foto bukti pekerjaan"), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (ActivityNotFoundException e) {
                    pendingFileCallback = null;
                    callback.onReceiveValue(null);
                    Toast.makeText(MainActivity.this, "Galeri tidak tersedia", Toast.LENGTH_LONG).show();
                    return false;
                }
            }
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                Uri uri = Uri.parse(origin);
                if (!HOST.equalsIgnoreCase(uri.getHost())) { callback.invoke(origin, false, false); return; }
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    callback.invoke(origin, true, false);
                } else {
                    pendingGeoOrigin = origin;
                    pendingGeoCallback = callback;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_REQUEST);
                }
            }
        });
        if (savedInstanceState != null) webView.restoreState(savedInstanceState);
        else webView.loadUrl(HOME);
        refreshFcmToken();
    }

    @Override protected void onResume() {
        super.onResume();
        // Refresh after returning from Android permission/settings screens and whenever the app resumes.
        if (webView != null) refreshFcmToken();
    }

    private class JosAndroidBridge {
        @JavascriptInterface public boolean areNotificationsEnabled() {
            return NotificationManagerCompat.from(MainActivity.this).areNotificationsEnabled();
        }
        @JavascriptInterface public void requestNotifications() {
            runOnUiThread(() -> requestNotificationPermission());
        }
        @JavascriptInterface public String getAppVersion() { return BuildConfig.VERSION_NAME; }
        @JavascriptInterface public String getFcmToken() {
            return getSharedPreferences("jos_mitra_push", MODE_PRIVATE).getString("fcm_token", "");
        }
        @JavascriptInterface public void refreshFcmToken() {
            runOnUiThread(() -> MainActivity.this.refreshFcmToken());
        }
        @JavascriptInterface public void openNotificationSettings() {
            runOnUiThread(() -> openAppNotificationSettings());
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.media.AudioAttributes notificationAudio = new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
            NotificationChannel orderChannel = new NotificationChannel(
                ORDER_NOTIFICATION_CHANNEL_ID, "Pesanan Baru JOS", NotificationManager.IMPORTANCE_HIGH);
            orderChannel.setDescription("Nada khusus saat ada pesanan baru yang tersedia.");
            orderChannel.enableVibration(true);
            orderChannel.setSound(Uri.parse("android.resource://" + getPackageName() + "/" + R.raw.jos_order_alert), notificationAudio);

            NotificationChannel generalChannel = new NotificationChannel(
                GENERAL_NOTIFICATION_CHANNEL_ID, "Notifikasi JOS Lainnya", NotificationManager.IMPORTANCE_HIGH);
            generalChannel.setDescription("Chat, perubahan status, pengumuman, dan pemberitahuan akun.");
            generalChannel.enableVibration(true);
            generalChannel.setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION), notificationAudio);

            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(orderChannel);
                manager.createNotificationChannel(generalChannel);
            }
        }
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, NOTIFICATION_PERMISSION_REQUEST);
            return;
        }
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            openAppNotificationSettings();
        } else {
            refreshFcmToken();
        }
    }

    private void openAppNotificationSettings() {
        Intent intent = new Intent();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.setAction(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
        }
        startActivity(intent);
    }

    private void refreshFcmToken() {
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                if (!task.isSuccessful() || task.getResult() == null) {
                    Exception failure = task.getException();
                    String detail = failure == null ? "Firebase tidak mengembalikan token." : failure.getClass().getSimpleName() + ": " + String.valueOf(failure.getMessage());
                    android.util.Log.e("JOS-Mitra-FCM", "Gagal mengambil token FCM: " + detail, failure);
                    notifyWebViewToken("", detail);
                    return;
                }
                String token = task.getResult().trim();
                if (token.isEmpty()) {
                    notifyWebViewToken("", "Firebase mengembalikan token kosong.");
                    return;
                }
                getSharedPreferences("jos_mitra_push", MODE_PRIVATE).edit().putString("fcm_token", token).apply();
                notifyWebViewToken(token, "");
            });
        } catch (Exception e) {
            android.util.Log.e("JOS-Mitra-FCM", "Gagal mengambil token FCM", e);
        }
    }

    private void notifyWebViewToken(String token, String error) {
        if (webView == null) return;
        String quotedToken = JSONObject.quote(token == null ? "" : token);
        String quotedError = JSONObject.quote(error == null ? "" : error);
        mainHandler.post(() -> {
            if (webView != null) webView.evaluateJavascript(
                "if(window.josOnFcmToken){window.josOnFcmToken(" + quotedToken + "," + quotedError + ");}", null);
        });
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && pendingFileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) result = new Uri[]{data.getData()};
            pendingFileCallback.onReceiveValue(result);
            pendingFileCallback = null;
        }
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == NOTIFICATION_PERMISSION_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted) refreshFcmToken();
            else Toast.makeText(this, "Izin notifikasi belum diberikan. Aktifkan melalui Pengaturan aplikasi.", Toast.LENGTH_LONG).show();
            return;
        }
        if (requestCode == LOCATION_REQUEST && pendingGeoCallback != null) {
            boolean granted = false;
            for (int result : grantResults) if (result == PackageManager.PERMISSION_GRANTED) granted = true;
            pendingGeoCallback.invoke(pendingGeoOrigin, granted, false);
            pendingGeoCallback = null;
            pendingGeoOrigin = null;
        }
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        webView.saveState(state);
        super.onSaveInstanceState(state);
    }
    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if (pendingFileCallback != null) pendingFileCallback.onReceiveValue(null);
        if (webView != null) { webView.stopLoading(); webView.destroy(); }
        super.onDestroy();
    }
    private int dp(int value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }
}
