package pro.sketchware.coins;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires 2 minutes before the next ad, even if the app is in the background. */
public class AdWarnReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        AdScheduler.onWarningAlarm(context.getApplicationContext());
    }
}
