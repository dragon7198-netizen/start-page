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

/** 주소 바꾸기 + 배경화면으로 설정하기 화면. */
public class SettingsActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final SharedPreferences prefs = getSharedPreferences(WebWallpaperService.PREFS, MODE_PRIVATE);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad * 2, pad, pad);
        root.setGravity(Gravity.TOP);

        TextView title = new TextView(this);
        title.setText("시작 페이지 배경화면");
        title.setTextSize(24);
        root.addView(title);

        TextView help = new TextView(this);
        help.setText("배경화면에 띄울 주소예요. 투두이스트를 쓰려면 주소 끝에 #token=토큰 을 붙여 저장하세요. 토큰은 이 태블릿에만 저장돼요.");
        help.setPadding(0, pad / 2, 0, pad / 2);
        root.addView(help);

        final EditText url = new EditText(this);
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        url.setText(prefs.getString(WebWallpaperService.KEY_URL, WebWallpaperService.DEFAULT_URL));
        root.addView(url);

        Button save = new Button(this);
        save.setText("주소 저장");
        save.setOnClickListener(v -> {
            String u = url.getText().toString().trim();
            if (!u.startsWith("https://")) { Toast.makeText(this, "https:// 로 시작하는 주소를 넣어 주세요", Toast.LENGTH_SHORT).show(); return; }
            prefs.edit().putString(WebWallpaperService.KEY_URL, u).apply();
            Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show();
        });
        root.addView(save);

        Button reset = new Button(this);
        reset.setText("기본 주소로 되돌리기");
        reset.setOnClickListener(v -> {
            url.setText(WebWallpaperService.DEFAULT_URL);
            prefs.edit().putString(WebWallpaperService.KEY_URL, WebWallpaperService.DEFAULT_URL).apply();
        });
        root.addView(reset);

        Button apply = new Button(this);
        apply.setText("배경화면으로 설정하기");
        apply.setOnClickListener(v -> {
            Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER);
            i.putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, WebWallpaperService.class));
            try { startActivity(i); }
            catch (Exception e) { startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); }
        });
        root.addView(apply);

        setContentView(root);
    }
}
