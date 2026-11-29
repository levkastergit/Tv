package ru.russkoetv;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.io.IOException;
import java.io.InputStream;
import java.util.Scanner;

/** Страница серии в выбранном онлайн-кинотеатре. */
public class EpisodeActivity extends Activity {
    private FrameLayout media;
    private WebView site;
    private View fullscreen;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private View errorPanel;
    private ProgressBar loading;
    private String page;
    private View cursor;
    private final Runnable hideCursor = () -> cursor.setVisibility(View.INVISIBLE);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_episode);
        int season = getIntent().getIntExtra("season", 1);
        int episode = getIntent().getIntExtra("episode", 1);
        EpisodeSource source = EpisodeSource.preferred(this);
        page = source.url(season, episode);
        ((TextView) findViewById(R.id.episode_title)).setText(getString(R.string.episode_title, season, episode));
        media = findViewById(R.id.media);
        cursor = findViewById(R.id.cursor);
        errorPanel = findViewById(R.id.error_panel);
        loading = findViewById(R.id.loading);
        findViewById(R.id.episodes).setOnClickListener(v -> finish());
        findViewById(R.id.change_source).setOnClickListener(v -> EpisodeSource.choose(this, this::recreate, null));
        findViewById(R.id.retry).setOnClickListener(v -> loadEpisode());
        if (source != EpisodeSource.CTC) {
            View store = findViewById(R.id.service_store);
            store.setVisibility(View.VISIBLE);
            store.setOnClickListener(v -> {
                String id = source == EpisodeSource.WINK ? "ru.rt.video.app.tv" : "ru.ivi.client";
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + id)));
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(this, R.string.no_market, Toast.LENGTH_LONG).show();
                }
            });
            findViewById(R.id.retry).setOnClickListener(v -> openService(source));
            openService(source);
            return;
        }
        try {
            site = new WebView(this);
        } catch (RuntimeException e) {
            findViewById(R.id.retry).setVisibility(View.GONE);
            showError(getString(R.string.episode_no_webview));
            return;
        }
        media.addView(site);
        site.getSettings().setJavaScriptEnabled(true);
        site.getSettings().setDomStorageEnabled(true);
        site.getSettings().setAllowFileAccess(false);
        site.getSettings().setAllowContentAccess(false);
        site.getSettings().setUseWideViewPort(true);
        site.getSettings().setLoadWithOverviewMode(true);
        site.getSettings().setMediaPlaybackRequiresUserGesture(false);
        CookieManager.getInstance().setAcceptThirdPartyCookies(site, true);
        String playerLayout = readScript("episode-player.js");
        String qualityScript = readScript("episode-playback.js");
        String controlsScript = readScript("episode-controls.js");
        boolean frameScripts = WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);
        if (frameScripts) {
            WebViewCompat.addDocumentStartJavaScript(site, controlsScript, java.util.Collections.singleton("*"));
            WebViewCompat.addDocumentStartJavaScript(site, qualityScript, new HashSet<>(Arrays.asList(
                    "https://ctc.ru", "https://*.ctc.ru", "https://*.more.tv", "https://*.videomore.ru",
                    "https://videomore.ru", "https://more.tv", "https://player.videoplatform.ru")));
        }
        site.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (request.isForMainFrame() ||
                        !EpisodeAds.isAd(uri.getHost(), uri.getPath())) return null;
                Map<String, String> headers = new HashMap<>();
                String origin = request.getRequestHeaders().get("Origin");
                headers.put("Access-Control-Allow-Origin", origin == null ? "*" : origin);
                headers.put("Access-Control-Allow-Credentials", "true");
                headers.put("Cache-Control", "no-store");
                return new WebResourceResponse("application/xml", "UTF-8", 200, "OK", headers,
                        new ByteArrayInputStream("<VAST version=\"3.0\"/>".getBytes(StandardCharsets.UTF_8)));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (source == EpisodeSource.CTC && page.equals(url) && page.equals(view.getUrl())) {
                    view.evaluateJavascript(playerLayout, null);
                    if (!frameScripts) {
                        view.evaluateJavascript(controlsScript, null);
                        view.evaluateJavascript(qualityScript, null);
                    }
                }
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !"https".equals(Uri.parse(url).getScheme());
            }

            @Override
            public void onReceivedError(WebView view, int code, String description, String url) {
                // Этот вариант вызывается только для основной страницы, в том числе на Android 5.
                showError(getString(R.string.episode_network_error));
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame()) {
                    showError(getString(R.string.episode_site_error, source.label, response.getStatusCode()));
                }
            }
        });
        site.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int progress) {
                loading.setProgress(progress);
                loading.setVisibility(progress < 100 && errorPanel.getVisibility() != View.VISIBLE
                        ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (fullscreen != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                fullscreen = view;
                fullscreenCallback = callback;
                site.setVisibility(View.INVISIBLE);
                media.addView(view);
                view.requestFocus();
            }

            @Override
            public void onHideCustomView() {
                closeFullscreen();
            }
        });
        media.post(() -> {
            cursor.setX((media.getWidth() - cursor.getWidth()) / 2f);
            cursor.setY((media.getHeight() - cursor.getHeight()) / 2f);
        });
        loadEpisode();
        if (!media.isInTouchMode()) {
            Toast.makeText(this, R.string.episode_controls, Toast.LENGTH_LONG).show();
        }
    }

    private void openService(EpisodeSource source) {
        String[] packages = source == EpisodeSource.WINK
                ? new String[]{"ru.rt.video.app.tv", "ru.rt.video.app.mobile"}
                : new String[]{"ru.ivi.client", "ru.ivi.client.global", "ru.ivi.client.huawei"};
        String episodePage = source == EpisodeSource.WINK && page.endsWith("/player")
                ? page.substring(0, page.length() - "/player".length()) : page;
        for (String pkg : packages) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(episodePage)).setPackage(pkg));
                finish();
                return;
            } catch (ActivityNotFoundException ignored) {
                // На разных телевизорах устанавливаются разные официальные варианты приложения.
            }
        }
        showError(getString(R.string.service_app_needed, source.label));
        findViewById(R.id.retry).requestFocus();
    }

    private String readScript(String name) {
        try (InputStream input = getAssets().open(name);
             Scanner reader = new Scanner(input, "UTF-8").useDelimiter("\\A")) {
            return reader.next();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private void loadEpisode() {
        errorPanel.setVisibility(View.GONE);
        media.setVisibility(View.VISIBLE);
        site.requestFocus();
        site.loadUrl(page);
    }

    private void showError(String message) {
        closeFullscreen();
        media.setVisibility(View.GONE);
        cursor.setVisibility(View.INVISIBLE);
        loading.setVisibility(View.GONE);
        ((TextView) findViewById(R.id.episode_error)).setText(message);
        errorPanel.setVisibility(View.VISIBLE);
        findViewById(site == null ? R.id.episodes : R.id.retry).requestFocus();
    }

    private void closeFullscreen() {
        if (fullscreen != null) {
            media.removeView(fullscreen);
            fullscreen = null;
            site.setVisibility(View.VISIBLE);
            fullscreenCallback.onCustomViewHidden();
            fullscreenCallback = null;
            site.requestFocus();
        }
    }

    // Пульт управляет и теми кнопками веб-плеера, на которые сайт не переводит фокус стрелками.
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (site == null || errorPanel.getVisibility() == View.VISIBLE) {
            return super.dispatchKeyEvent(event);
        }
        int dx = 0, dy = 0;
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_MENU:
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    closeFullscreen();
                    Runnable layout = EpisodeSource.preferred(this) == EpisodeSource.CTC
                            ? () -> site.evaluateJavascript("if(window.toggleEpisodeLayout)window.toggleEpisodeLayout()", null)
                            : null;
                    EpisodeSource.choose(this, this::recreate, layout,
                            () -> site.evaluateJavascript("if(window.tvEpisodeSound)window.tvEpisodeSound()", null));
                }
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                if (event.getAction() == KeyEvent.ACTION_UP && !event.isCanceled()) {
                    tapCursor();
                }
                return true;
            default: return super.dispatchKeyEvent(event);
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            float step = getResources().getDisplayMetrics().density * (event.getRepeatCount() > 2 ? 28 : 8);
            float y = cursor.getY() + dy * step;
            int bottom = media.getHeight() - cursor.getHeight();
            if (fullscreen == null && (y > bottom || y < 0)) {
                site.scrollBy(0, dy * Math.round(step * 3));
            }
            cursor.setX(Math.max(0, Math.min(media.getWidth() - cursor.getWidth(), cursor.getX() + dx * step)));
            cursor.setY(Math.max(0, Math.min(bottom, y)));
            revealCursor();
        }
        return true;
    }

    private void tapCursor() {
        revealCursor();
        long time = SystemClock.uptimeMillis();
        float x = cursor.getX() + cursor.getWidth() / 2f;
        float y = cursor.getY() + cursor.getHeight() / 2f;
        MotionEvent tap = MotionEvent.obtain(time, time, MotionEvent.ACTION_DOWN, x, y, 0);
        tap.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        media.dispatchTouchEvent(tap);
        tap.setAction(MotionEvent.ACTION_UP);
        media.dispatchTouchEvent(tap);
        tap.recycle();
    }

    private void revealCursor() {
        cursor.setVisibility(View.VISIBLE);
        cursor.removeCallbacks(hideCursor);
        cursor.postDelayed(hideCursor, 2500);
    }

    @Override
    public void onBackPressed() {
        if (fullscreen != null) {
            closeFullscreen();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        if (site != null) site.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (site != null) site.onResume();
    }

    @Override
    protected void onDestroy() {
        cursor.removeCallbacks(hideCursor);
        closeFullscreen();
        if (site != null) {
            media.removeView(site);
            site.destroy();
        }
        super.onDestroy();
    }
}
