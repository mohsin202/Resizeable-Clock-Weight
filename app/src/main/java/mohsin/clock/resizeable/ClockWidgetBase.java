package mohsin.clock.resizeable;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.os.Bundle;

/** Redraws the digits whenever the widget is added, resized or the minute changes. */
public abstract class ClockWidgetBase extends AppWidgetProvider {

    protected ClockWidgetBase(int defaultLines) { }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        BroadcastReceiver.PendingResult pr = goAsync();
        ClockUpdater.reschedule(context);      // also heals a broken minute chain
        for (int id : ids) ClockUpdater.update(context, manager, id);
        WeatherFetcher.maybeRefresh(context.getApplicationContext(), pr);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        ClockUpdater.update(context, manager, id);
    }

    @Override
    public void onDeleted(Context context, int[] ids) {
        for (int id : ids) Prefs.delete(context, id);
    }

    @Override
    public void onEnabled(Context context) { ClockUpdater.reschedule(context); }

    @Override
    public void onDisabled(Context context) { ClockUpdater.reschedule(context); }
}
