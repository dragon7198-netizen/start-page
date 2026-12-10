package com.startpage.wallpaper;

import android.app.Activity;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.app.DatePickerDialog;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.Locale;

/** 주소·토큰 저장 + 배경화면으로 설정하기 화면. 토큰은 ●●●로 가려서 보여 줍니다. */
public class SettingsActivity extends Activity {
    private SharedPreferences prefs;
    private TextView tokenState;
    private LinearLayout ddList;
    private String pickedDate = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(WebWallpaperService.PREFS, MODE_PRIVATE);
        migrateTokenFromUrl();
        int pad = (int) (24 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad * 2, pad, pad);
        root.setGravity(Gravity.TOP);

        TextView title = new TextView(this);
        title.setText("시작 페이지 배경화면");
        title.setTextSize(24);
        root.addView(title);

        root.addView(label("배경화면에 띄울 주소", pad));
        final EditText url = new EditText(this);
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        url.setText(prefs.getString(WebWallpaperService.KEY_URL, WebWallpaperService.DEFAULT_URL));
        root.addView(url);

        Button save = new Button(this);
        save.setText("주소 저장");
        save.setOnClickListener(v -> {
            String u = url.getText().toString().trim();
            if (!u.startsWith("https://")) { toast("https:// 로 시작하는 주소를 넣어 주세요"); return; }
            if (u.contains("#")) u = u.substring(0, u.indexOf('#')); // 토큰은 아래 칸에서만 받음
            url.setText(u);
            prefs.edit().putString(WebWallpaperService.KEY_URL, u).apply();
            toast("주소를 저장했어요");
        });
        root.addView(save);

        Button reset = new Button(this);
        reset.setText("기본 주소로 되돌리기");
        reset.setOnClickListener(v -> {
            url.setText(WebWallpaperService.DEFAULT_URL);
            prefs.edit().putString(WebWallpaperService.KEY_URL, WebWallpaperService.DEFAULT_URL).apply();
        });
        root.addView(reset);

        root.addView(label("투두이스트 토큰 (이 태블릿에만 저장, 백업에도 포함되지 않아요)", pad));
        tokenState = new TextView(this);
        root.addView(tokenState);
        final EditText token = new EditText(this);
        token.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        token.setHint("새 토큰 붙여 넣기");
        root.addView(token);

        Button saveToken = new Button(this);
        saveToken.setText("토큰 저장");
        saveToken.setOnClickListener(v -> {
            String t = token.getText().toString().trim();
            if (!t.matches("[A-Za-z0-9]+")) { toast("토큰을 다시 확인해 주세요"); return; }
            prefs.edit().putString(WebWallpaperService.KEY_TOKEN, t).apply();
            token.setText("");
            showTokenState();
            toast("토큰을 저장했어요");
        });
        root.addView(saveToken);

        Button clearToken = new Button(this);
        clearToken.setText("토큰 지우기");
        clearToken.setOnClickListener(v -> {
            prefs.edit().remove(WebWallpaperService.KEY_TOKEN).apply();
            showTokenState();
            toast("토큰을 지웠어요. 배경화면에서도 투두이스트 연결이 끊겨요.");
        });
        root.addView(clearToken);
        showTokenState();

        // ── D-day: 여기서 적으면 배경화면 시계 아래에 남은 날이 보여요 ──
        root.addView(label("D-day (이 태블릿에만 저장)", pad));
        ddList = new LinearLayout(this);
        ddList.setOrientation(LinearLayout.VERTICAL);
        root.addView(ddList);
        final EditText ddName = new EditText(this);
        ddName.setHint("이름 (예: 국시 필기)");
        ddName.setSingleLine(true);
        root.addView(ddName);
        final Button ddDate = new Button(this);
        ddDate.setText("날짜 고르기");
        ddDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (dp, y, m, d) -> {
                pickedDate = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
                ddDate.setText("날짜: " + pickedDate.replace('-', '.'));
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });
        root.addView(ddDate);
        Button ddAdd = new Button(this);
        ddAdd.setText("D-day 추가");
        ddAdd.setOnClickListener(v -> {
            String n = ddName.getText().toString().trim();
            if (n.isEmpty() || pickedDate.isEmpty()) { toast("이름과 날짜를 모두 넣어 주세요"); return; }
            if (n.length() > 20) n = n.substring(0, 20);
            try {
                JSONArray a = loadDdays();
                a.put(new JSONObject().put("name", n).put("date", pickedDate));
                saveDdays(a);
            } catch (Exception ignored) {}
            ddName.setText(""); pickedDate = ""; ddDate.setText("날짜 고르기");
            showDdays();
        });
        root.addView(ddAdd);
        showDdays();

        Button apply = new Button(this);
        apply.setText("배경화면으로 설정하기");
        apply.setOnClickListener(v -> {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, WebWallpaperService.class));
            try { startActivity(i); }
            catch (Exception e) { startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); }
        });
        root.addView(apply);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    /** 예전 방식(주소 끝 #token=)으로 저장된 토큰을 토큰 칸으로 옮기고 주소에서는 지움. */
    private void migrateTokenFromUrl() {
        String u = prefs.getString(WebWallpaperService.KEY_URL, WebWallpaperService.DEFAULT_URL);
        int i = u.indexOf("#token=");
        if (i < 0) return;
        String t = u.substring(i + 7).replaceAll("[^A-Za-z0-9].*$", "");
        SharedPreferences.Editor e = prefs.edit().putString(WebWallpaperService.KEY_URL, u.substring(0, i));
        if (!t.isEmpty()) e.putString(WebWallpaperService.KEY_TOKEN, t);
        e.apply();
    }

    private JSONArray loadDdays() {
        try { return new JSONArray(prefs.getString(WebWallpaperService.KEY_DDAYS, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void saveDdays(JSONArray a) {
        prefs.edit().putString(WebWallpaperService.KEY_DDAYS, a.toString()).apply();
    }

    private void showDdays() {
        ddList.removeAllViews();
        final JSONArray a = loadDdays();
        if (a.length() == 0) { TextView t = new TextView(this); t.setText("등록된 D-day 없음"); ddList.addView(t); return; }
        for (int i = 0; i < a.length(); i++) {
            final int idx = i;
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView t = new TextView(this);
            t.setText(o.optString("name") + "  ·  " + o.optString("date").replace('-', '.'));
            t.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            Button del = new Button(this);
            del.setText("삭제");
            del.setOnClickListener(v -> { a.remove(idx); saveDdays(a); showDdays(); });
            row.addView(t); row.addView(del);
            ddList.addView(row);
        }
    }

    private void showTokenState() {
        String t = prefs.getString(WebWallpaperService.KEY_TOKEN, "");
        tokenState.setText(t.isEmpty() ? "저장된 토큰 없음" : "저장됨: ●●●●●●" + t.substring(Math.max(0, t.length() - 4)));
    }

    private TextView label(String text, int pad) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setPadding(0, pad, 0, pad / 4);
        return tv;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
