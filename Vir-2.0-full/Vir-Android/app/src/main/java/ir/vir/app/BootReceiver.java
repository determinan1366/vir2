package ir.vir.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Alarms.syncAll(c, Alarms.prefs(c).getString("tasks", "[]"));
    }
}
