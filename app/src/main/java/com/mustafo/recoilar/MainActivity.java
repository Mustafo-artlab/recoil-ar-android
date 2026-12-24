package com.mustafo.recoilar;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

import com.yandex.mobile.ads.common.AdError;
import com.yandex.mobile.ads.common.AdRequestConfiguration;
import com.yandex.mobile.ads.common.AdRequestError;
import com.yandex.mobile.ads.common.ImpressionData;
import com.yandex.mobile.ads.rewarded.Reward;
import com.yandex.mobile.ads.rewarded.RewardedAdEventListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoadListener;
import com.yandex.mobile.ads.rewarded.RewardedAdLoader;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String GAME_URL = "https://mustafo-artlab.github.io/Recoil-AR/";
    private static final int PERMISSIONS_REQ_CODE = 101;

    private WebView webView;
    private RewardedAdLoader yandexLoader;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Oq chiziqchani yo'qotish: panel fonini shaffof, oyna fonini qora qilish
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getWindow().setNavigationBarContrastEnforced(false);
        }

        // O'yin vaqtida ekran o'chmasligi va kamera tirqishi (notch) qismigacha to'liq ochilishi
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }

        // Reklama SDK larini ishga tushirish
        MobileAds.initialize(this, status -> {});
        yandexLoader = new RewardedAdLoader(this);

        // Kamera va GPS ruxsatlarini birga so'rash
        List<String> needed = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    needed.toArray(new String[0]), PERMISSIONS_REQ_CODE);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        webView = new WebView(this);
        webView.setBackgroundColor(Color.BLACK);
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        setContentView(root);

        getWindow().getDecorView().post(this::hideSystemUI);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setGeolocationEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }
        });

        webView.addJavascriptInterface(new AdsBridge(), "AndroidAds");
        webView.loadUrl(GAME_URL);
    }

    // Tepa panel va pastki chiziqchani barcha Android/Xiaomi versiyalarida yashirish
    @SuppressWarnings("deprecation")
    private void hideSystemUI() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.hide(WindowInsetsCompat.Type.systemBars());
            controller.setSystemBarsBehavior(
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            );
        }

        View decorView = getWindow().getDecorView();
        decorView.setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
        );
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            hideSystemUI();
        }
    }

    private void notifyRewardEarned() {
        runOnUiThread(() -> {
            hideSystemUI();
            webView.evaluateJavascript(
                    "window.onRewardedAdComplete && window.onRewardedAdComplete();", null);
        });
    }

    private void notifyAdFailed(String message) {
        String safe = message.replace("'", "\\'");
        runOnUiThread(() -> {
            hideSystemUI();
            webView.evaluateJavascript(
                    "window.onRewardedAdFailed && window.onRewardedAdFailed('" + safe + "');", null);
        });
    }

    private void loadYandexRewarded(String yandexId, Runnable fallbackRunnable) {
        if (yandexId == null || yandexId.isEmpty()) {
            if (fallbackRunnable != null) fallbackRunnable.run();
            else notifyAdFailed("Reklama topilmadi.");
            return;
        }

        yandexLoader.setAdLoadListener(new RewardedAdLoadListener() {
            @Override
            public void onAdLoaded(@NonNull com.yandex.mobile.ads.rewarded.RewardedAd ad) {
                ad.setAdEventListener(new RewardedAdEventListener() {
                    @Override public void onAdShown() {}
                    @Override public void onAdClicked() {}
                    @Override public void onAdImpression(@Nullable ImpressionData impressionData) {}
                    @Override public void onAdDismissed() {
                        runOnUiThread(() -> hideSystemUI());
                    }

                    @Override
                    public void onAdFailedToShow(@NonNull AdError adError) {
                        if (fallbackRunnable != null) fallbackRunnable.run();
                        else notifyAdFailed("Reklamani ko'rsatib bo'lmadi.");
                    }

                    @Override
                    public void onRewarded(@NonNull Reward reward) {
                        notifyRewardEarned();
                    }
                });
                ad.show(MainActivity.this);
            }

            @Override
            public void onAdFailedToLoad(@NonNull AdRequestError error) {
                if (fallbackRunnable != null) {
                    fallbackRunnable.run();
                } else {
                    notifyAdFailed("Hozircha reklama mavjud emas, keyinroq urinib ko'ring.");
                }
            }
        });

        AdRequestConfiguration config = new AdRequestConfiguration.Builder(yandexId).build();
        yandexLoader.loadAd(config);
    }

    private void loadAdMobRewarded(String admobId, Runnable fallbackRunnable) {
        if (admobId == null || admobId.isEmpty()) {
            if (fallbackRunnable != null) fallbackRunnable.run();
            else notifyAdFailed("Reklama topilmadi.");
            return;
        }

        AdRequest request = new AdRequest.Builder().build();
        RewardedAd.load(this, admobId, request, new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                ad.show(MainActivity.this, rewardItem -> notifyRewardEarned());
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError error) {
                if (fallbackRunnable != null) {
                    fallbackRunnable.run();
                } else {
                    notifyAdFailed("Hozircha reklama mavjud emas, keyinroq urinib ko'ring.");
                }
            }
        });
    }

    public class AdsBridge {

        @JavascriptInterface
        public void showRewardedSmart(String yandexId, String admobId, boolean preferYandex) {
            runOnUiThread(() -> {
                if (preferYandex) {
                    loadYandexRewarded(yandexId, () -> loadAdMobRewarded(admobId, null));
                } else {
                    loadAdMobRewarded(admobId, () -> loadYandexRewarded(yandexId, null));
                }
            });
        }

        @JavascriptInterface
        public void showRewarded() {
            showRewardedSmart("R-M-20731353-1", "ca-app-pub-3940256099942544/5224354917", true);
        }
    }
}
