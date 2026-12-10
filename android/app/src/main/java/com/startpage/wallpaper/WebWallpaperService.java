package com.startpage.wallpaper;

import android.annotation.SuppressLint;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** 시작 페이지(웹 주소)를 광고 없이 배경화면으로 그려 주는 서비스. */
public class WebWallpaperService extends WallpaperService {
    static final String PREFS = "settings";
    static final String KEY_URL = "url";
    static final String KEY_TOKEN = "token";
    static final String DEFAULT_URL = "https://dragon7198-netizen.github.io/start-page/?wall";

    @Override public Engine onCreateEngine() { return new WebEngine(); }

    class WebEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private WebView web;
        private SharedPreferences prefs;
        private boolean visible;
        private int width, height;
        private long fastUntil; // 터치 직후 잠깐 빠르게 다시 그리기

        private final Runnable loop = new Runnable() {
            @Override public void run() {
                drawFrame();
                if (visible) handler.postDelayed(this, SystemClock.uptimeMillis() < fastUntil ? 33 : 1000);
            }
        };

        @SuppressLint("SetJavaScriptEnabled")
        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(false); // 탭은 onCommand로만 받음(홈 화면 넘기기와 충돌 방지)
            prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            prefs.registerOnSharedPreferenceChangeListener(this);
            web = new WebView(WebWallpaperService.this);
            web.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            web.setBackgroundColor(0xff0a0a0a);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            web.setWebViewClient(new WebViewClient() {
                @Override public void onPageFinished(WebView v, String u) { relayout(); fastUntil = SystemClock.uptimeMillis() + 2000; }
            });
            // 페이지를 불러오기 전에 화면 크기를 먼저 정해 둠(크기 0에서 그려진 부분이 찌그러지지 않도록)
            DisplayMetrics dm = getResources().getDisplayMetrics();
            width = dm.widthPixels; height = dm.heightPixels;
            relayout();
            web.loadUrl(currentUrl());
        }

        /** 저장된 주소 + 토큰(# 뒤에 붙여서 서버로는 전송되지 않음). */
        private String currentUrl() {
            String url = prefs.getString(KEY_URL, DEFAULT_URL);
            String token = prefs.getString(KEY_TOKEN, "");
            if (token.isEmpty()) return url;
            int hash = url.indexOf('#');
            if (hash >= 0) url = url.substring(0, hash);
            return url + "#token=" + token;
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            if ((KEY_URL.equals(key) || KEY_TOKEN.equals(key)) && web != null) web.loadUrl(currentUrl());
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            super.onSurfaceChanged(holder, format, w, h);
            width = w; height = h;
            relayout();
            fastUntil = SystemClock.uptimeMillis() + 1500;
            drawFrame();
        }

        @Override public void onVisibilityChanged(boolean v) {
            visible = v;
            handler.removeCallbacks(loop);
            if (v) { web.onResume(); web.resumeTimers(); handler.post(loop); }
            else { web.onPause(); }
        }

        @Override public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            if ("android.wallpaper.tap".equals(action) && web != null) {
                long t = SystemClock.uptimeMillis();
                MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
                MotionEvent up = MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_UP, x, y, 0);
                web.dispatchTouchEvent(down);
                web.dispatchTouchEvent(up);
                down.recycle(); up.recycle();
                fastUntil = t + 1500;
                handler.removeCallbacks(loop);
                if (visible) handler.post(loop);
            }
            return null;
        }

        private void relayout() {
            if (web == null || width == 0 || height == 0) return;
            web.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
            web.layout(0, 0, width, height);
            web.invalidate();
        }

        private void drawFrame() {
            if (width == 0 || height == 0 || web == null) return;
            SurfaceHolder holder = getSurfaceHolder();
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c != null) { c.drawColor(0xff0a0a0a); web.draw(c); }
            } catch (Exception ignored) {
            } finally {
                if (c != null) try { holder.unlockCanvasAndPost(c); } catch (Exception ignored) {}
            }
        }

        @Override public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            handler.removeCallbacks(loop);
            super.onSurfaceDestroyed(holder);
        }

        @Override public void onDestroy() {
            handler.removeCallbacks(loop);
            if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
            if (web != null) { web.destroy(); web = null; }
            super.onDestroy();
        }
    }
}
