package ir.vir.app;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.media.RingtoneManager;
import android.media.Ringtone;
import org.json.JSONObject;
import android.webkit.ValueCallback;

public class MainActivity extends Activity {
    WebView web;
    ValueCallback<Uri[]> fileCb;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 21) w.setStatusBarColor(Color.parseColor("#E0322A"));
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(Intent.createChooser(i, "انتخاب عکس پروفایل"), 43);
                } catch (Exception e) {
                    fileCb = null;
                    return false;
                }
                return true;
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                if (url.startsWith("file:")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        Alarms.createChannel(this);
        askPerms();
    }

    void askPerms() {
        if (Build.VERSION.SDK_INT < 23) return;
        java.util.ArrayList<String> need = new java.util.ArrayList<String>();
        if (checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) need.add(Manifest.permission.SEND_SMS);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) need.add("android.permission.POST_NOTIFICATIONS");
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 7);
    }

    @Override
    protected void onResume() {
        super.onResume();
        Tones.stop();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 43) {
            if (fileCb != null) {
                Uri[] r = null;
                if (res == RESULT_OK && data != null && data.getData() != null) r = new Uri[]{data.getData()};
                fileCb.onReceiveValue(r);
                fileCb = null;
            }
            return;
        }
        if (req != 42 || res != RESULT_OK || data == null) return;
        Uri u = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
        if (u == null) return;
        String title = "";
        try { Ringtone r = RingtoneManager.getRingtone(this, u); if (r != null) title = r.getTitle(this); } catch (Exception e) { }
        Tones.prefs(this).edit().putString("toneUri", u.toString()).putString("toneTitle", title).putString("tone", "system").apply();
        web.evaluateJavascript("window.onTonePicked&&onTonePicked(" + JSONObject.quote(title) + ")", null);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    class Bridge {
        @JavascriptInterface
        public String sendSms(String phone, String text) {
            if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
                runOnUiThread(new Runnable() { public void run() { askPerms(); } });
                return "perm";
            }
            if (Alarms.sendSms(MainActivity.this, phone, text)) return "ok";
            try {
                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + phone));
                i.putExtra("sms_body", text);
                startActivity(i);
            } catch (Exception e) { }
            return "intent";
        }

        @JavascriptInterface
        public void syncAll(String json) {
            Alarms.syncAll(MainActivity.this, json);
        }

        @JavascriptInterface
        public void setSound(String id, int vol, boolean on) {
            Tones.prefs(MainActivity.this).edit().putString("tone", id).putInt("vol", vol).putBoolean("soundOn", on).apply();
        }

        @JavascriptInterface
        public void previewTone(String id, int vol) {
            Tones.playAsync(getApplicationContext(), id, vol, 4);
        }

        @JavascriptInterface
        public String toneTitle() {
            return Tones.prefs(MainActivity.this).getString("toneTitle", "");
        }

        @JavascriptInterface
        public void pickTone() {
            runOnUiThread(new Runnable() { public void run() {
                try {
                    Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM | RingtoneManager.TYPE_RINGTONE);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "صدای زنگ ویر");
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                    String cur = Tones.prefs(MainActivity.this).getString("toneUri", null);
                    if (cur != null) i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(cur));
                    startActivityForResult(i, 42);
                } catch (Exception e) { }
            } });
        }

        @JavascriptInterface
        public void requestPerms() {
            runOnUiThread(new Runnable() { public void run() { askPerms(); } });
        }
    }
}
