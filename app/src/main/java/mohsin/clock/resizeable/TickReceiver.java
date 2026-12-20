package mohsin.clock.resizeable;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fires every minute (alarm), and after reboot / time or timezone change / app update. */
public class TickReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        PendingResult pr = goAsync();
        ClockUpdater.updateAll(context);
        WeatherFetcher.maybeRefresh(context.getApplicationContext(), pr);
    }
}
