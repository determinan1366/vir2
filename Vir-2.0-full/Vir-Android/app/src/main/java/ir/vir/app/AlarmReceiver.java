package ir.vir.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        final String j = i.getStringExtra("json");
        if (j == null) return;
        final Context ac = c.getApplicationContext();
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try { Alarms.fire(ac, j); } finally { pr.finish(); }
            }
        }).start();
    }
}
