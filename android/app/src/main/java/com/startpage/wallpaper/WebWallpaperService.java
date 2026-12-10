package com.startpage.wallpaper;

import android.annotation.SuppressLint;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.content.Intent;
import android.net.Uri;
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
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/** 시작 페이지(웹 주소)를 광고 없이 배경화면으로 그려 주는 서비스. */
public class WebWallpaperService extends WallpaperService {
    static final String PREFS = "settings";
    static final String KEY_URL = "url";
    static final String KEY_TOKEN = "token";
    static final String KEY_DDAYS = "ddays"; // [{"name":..,"date":"yyyy-mm-dd"}]
    static final String DEFAULT_URL = "https://dragon7198-netizen.github.io/start-page/?wall";

    @Override public Engine onCreateEngine() { return new WebEngine(); }

    class WebEngine extends Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
        private final Handler handler = new Handler(Looper.getMainLooper());
        private WebView web;
        private SharedPreferences prefs;
        private boolean visible, destroyed;
        private int width, height;
        private long fastUntil, hiddenAt; // 터치 직후 잠깐 빠르게 다시 그리기

        private final Runnable loop = new Runnable() {
            @Override public void run() {
                drawFrame();
                if (visible) handler.postDelayed(this, SystemClock.uptimeMillis() < fastUntil ? 33 : 10000);
            }
        };

        @SuppressLint("SetJavaScriptEnabled")
        @Override public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(true); // 짧게 톡 누른 것만 탭으로 처리(밀기는 홈 화면 넘기기로 둠)
            prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            prefs.registerOnSharedPreferenceChangeListener(this);
            createWeb();
        }

        /** 배경화면용 웹 화면을 만들고 페이지를 불러옴 */
        @SuppressLint("SetJavaScriptEnabled")
        private void createWeb() {
            web = new WebView(WebWallpaperService.this);
            web.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            web.setBackgroundColor(0xff0a0a0a);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            web.setWebViewClient(new WebViewClient() {
                @Override public void onPageFinished(WebView v, String u) { relayout(); fastUntil = SystemClock.uptimeMillis() + 2000; }
                /** 웹 엔진(페이지를 그리는 부분)이 멈추거나 업데이트로 꺼지면, 새로 만들어 다시 띄움 */
                @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                    if (v == web) { web = null; handler.post(WebEngine.this::recreateWeb); }
                    try { v.destroy(); } catch (Exception ignored) {}
                    return true; // true = 앱 전체가 꺼지지 않게 함
                }
                /** 인터넷이 없어 페이지를 못 불러오면 1분 뒤 다시 시도 */
                @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                    if (r.isForMainFrame()) {
                        handler.removeCallbacks(retryLoad);
                        handler.postDelayed(retryLoad, 60000);
                    }
                }
                /** 바로가기 등 다른 사이트 링크는 배경화면 안이 아니라 브라우저 앱에서 열기 */
                @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                    Uri target = r.getUrl();
                    Uri home = Uri.parse(prefs.getString(KEY_URL, DEFAULT_URL));
                    if (target.getHost() != null && target.getHost().equals(home.getHost())) return false;
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, target);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception ignored) {}
                    return true;
                }
            });
            // 페이지를 불러오기 전에 화면 크기를 먼저 정해 둠(크기 0에서 그려진 부분이 찌그러지지 않도록)
            if (width == 0 || height == 0) {
                DisplayMetrics dm = getResources().getDisplayMetrics();
                width = dm.widthPixels; height = dm.heightPixels;
            }
            relayout();
            web.loadUrl(currentUrl());
        }

        private void recreateWeb() {
            if (destroyed || web != null) return;
            createWeb();
            fastUntil = SystemClock.uptimeMillis() + 3000;
            if (visible) { handler.removeCallbacks(loop); handler.post(loop); }
        }

        private final Runnable retryLoad = new Runnable() {
            @Override public void run() { if (web != null) web.loadUrl(currentUrl()); }
        };

        /** 저장된 주소 + 토큰·D-day(# 뒤에 붙여서 서버로는 전송되지 않음). */
        private String currentUrl() {
            String url = prefs.getString(KEY_URL, DEFAULT_URL);
            int hash = url.indexOf('#');
            if (hash >= 0) url = url.substring(0, hash);
            String token = prefs.getString(KEY_TOKEN, "");
            // D-day는 투두이스트 'D-day' 프로젝트에서 불러오므로, 예전에 앱에서 적은 태블릿 전용 D-day는 비움
            String dd = "[]";
            StringBuilder h = new StringBuilder();
            if (!token.isEmpty()) h.append("token=").append(token);
            if (h.length() > 0) h.append('&');
            h.append("dd=").append(Uri.encode(dd));
            return url + "#" + h;
        }

        @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
            if ((KEY_URL.equals(key) || KEY_TOKEN.equals(key) || KEY_DDAYS.equals(key)) && web != null) web.loadUrl(currentUrl());
        }

        @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int w, int h) {
            // (web이 잠깐 없을 때도 안전하도록 relayout 안에서 확인함)
            super.onSurfaceChanged(holder, format, w, h);
            width = w; height = h;
            relayout();
            fastUntil = SystemClock.uptimeMillis() + 1500;
            drawFrame();
        }

        @Override public void onVisibilityChanged(boolean v) {
            visible = v;
            handler.removeCallbacks(loop);
            if (web == null) return;
            if (v) {
                web.onResume(); web.resumeTimers();
                // 5분 넘게 안 보였으면 시계·날씨·할 일을 한 번에 새로 불러옴
                if (hiddenAt > 0 && SystemClock.uptimeMillis() - hiddenAt > 5 * 60000)
                    web.evaluateJavascript("window.__wallRefresh && window.__wallRefresh()", null);
                else web.evaluateJavascript("window.__wallTick && window.__wallTick()", null); // 시계만 바로 맞춤
                fastUntil = SystemClock.uptimeMillis() + 1500; // 시계가 바로 맞춰지도록 잠깐 빠르게 그림
                handler.post(loop);
            } else {
                // 안 보일 때는 그리기뿐 아니라 페이지 안의 타이머(데이터 불러오기)도 멈춤
                hiddenAt = SystemClock.uptimeMillis();
                web.onPause(); web.pauseTimers();
            }
        }

        private float downX, downY; private long downTime, lastTap;

        @Override public void onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX(); downY = e.getY(); downTime = e.getEventTime(); break;
                case MotionEvent.ACTION_UP:
                    float slop = 12 * getResources().getDisplayMetrics().density;
                    if (Math.abs(e.getX() - downX) < slop && Math.abs(e.getY() - downY) < slop
                            && e.getEventTime() - downTime < 400) tap(downX, downY);
                    break;
            }
        }

        /** 홈 화면 앱이 따로 보내 주는 탭 신호(위의 터치와 겹치면 한 번만 처리) */
        @Override public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
            if ("android.wallpaper.tap".equals(action)) tap(x, y);
            return null;
        }

        /** 누른 자리에 있는 버튼·링크·체크박스를 페이지 안에서 직접 눌러 줌 */
        private void tap(float x, float y) {
            long now = SystemClock.uptimeMillis();
            if (web == null || now - lastTap < 350) return;
            lastTap = now;
            float d = getResources().getDisplayMetrics().density;
            String js = "(function(){var el=document.elementFromPoint(" + (x / d) + "," + (y / d) + ");"
                    + "if(!el)return;var t=el.closest('a,button,input,label,select,summary')||el;"
                    + "if(t.tagName==='A'&&t.target==='_blank'){location.href=t.href;return;}"
                    + "t.click();})()";
            web.evaluateJavascript(js, null);
            fastUntil = now + 1500;
            handler.removeCallbacks(loop);
            if (visible) handler.post(loop);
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
            destroyed = true;
            handler.removeCallbacks(loop);
            handler.removeCallbacks(retryLoad);
            if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(this);
            if (web != null) { web.destroy(); web = null; }
            super.onDestroy();
        }
    }
}
