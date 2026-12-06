package ir.vir.app;

import android.Manifest;
import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.telephony.SmsManager;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class Alarms {
    static final String CH = "vir_alarm2";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("vir", Context.MODE_PRIVATE); }

    static int flags() { return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0); }

    static PendingIntent pi(Context c, JSONObject o, int code) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.setAction("ir.vir.app.ALARM." + code);
        i.putExtra("json", o == null ? "{}" : o.toString());
        return PendingIntent.getBroadcast(c, code, i, flags());
    }

    static void syncAll(Context c, String json) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            SharedPreferences p = prefs(c);
            JSONArray old = new JSONArray(p.getString("tasks", "[]"));
            for (int k = 0; k < old.length(); k++) {
                int code = old.getJSONObject(k).getString("id").hashCode();
                am.cancel(pi(c, null, code));
            }
            JSONArray arr = new JSONArray(json);
            long now = System.currentTimeMillis();
            for (int k = 0; k < arr.length(); k++) {
                JSONObject o = arr.getJSONObject(k);
                long at = o.getLong("at");
                if (at <= now) continue;
                PendingIntent pin = pi(c, o, o.getString("id").hashCode());
                try {
                    if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pin);
                    else am.setExact(AlarmManager.RTC_WAKEUP, at, pin);
                } catch (SecurityException se) {
                    if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pin);
                    else am.set(AlarmManager.RTC_WAKEUP, at, pin);
                }
            }
            p.edit().putString("tasks", json).apply();
        } catch (Exception e) { }
    }

    static void createChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(CH, "هشدار کارها", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("یادآوری کارهای ثبت‌شده در ویر");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 500, 250, 500, 250, 800});
        ch.setSound(null, null);
        try { nm.deleteNotificationChannel("vir_alarm"); } catch (Exception e) { }
        nm.createNotificationChannel(ch);
    }

    static boolean sendSms(Context c, String phone, String text) {
        try {
            if (phone == null || phone.length() < 5) return false;
            if (Build.VERSION.SDK_INT >= 23 && c.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return false;
            SmsManager sm = SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(text);
            if (parts.size() > 1) sm.sendMultipartTextMessage(phone, null, parts, null, null);
            else sm.sendTextMessage(phone, null, text, null, null);
            return true;
        } catch (Exception e) { return false; }
    }

    static void fire(Context c, String json) {
        try {
            JSONObject o = new JSONObject(json);
            String id = o.optString("id", "x");
            createChannel(c);
            Intent open = new Intent(c, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent cpi = PendingIntent.getActivity(c, id.hashCode(), open, flags());
            int small = c.getResources().getIdentifier("ic_stat", "drawable", c.getPackageName());
            Notification.Builder nb = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
            nb.setSmallIcon(small).setContentTitle("ویر: " + o.optString("title"))
              .setContentText(o.optString("body")).setStyle(new Notification.BigTextStyle().bigText(o.optString("body")))
              .setContentIntent(cpi).setAutoCancel(true).setColor(0xFFE0322A)
              .setCategory(Notification.CATEGORY_ALARM).setPriority(Notification.PRIORITY_MAX)
              .setDefaults(Notification.DEFAULT_VIBRATE | Notification.DEFAULT_LIGHTS);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            nm.notify(id.hashCode(), nb.build());
            if (o.optBoolean("auto")) sendSms(c, o.optString("phone"), o.optString("sms"));
            SharedPreferences sp = prefs(c);
            if (sp.getBoolean("soundOn", true)) Tones.play(c, sp.getString("tone", "classic"), sp.getInt("vol", 80), 25);
        } catch (Exception e) { }
    }
}
