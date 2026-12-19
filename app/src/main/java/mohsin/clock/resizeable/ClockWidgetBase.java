package mohsin.clock.resizeable;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Redraws the digits whenever the widget is added, resized or the minute changes. */
public abstract class ClockWidgetBase extends AppWidgetProvider {

    private final int lines;   // 1 = "02:15", 2 = "02" over "15"

    protected ClockWidgetBase(int lines) {
        this.lines = lines;
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) ClockUpdater.update(context, manager, id, lines);
        ClockUpdater.reschedule(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        ClockUpdater.update(context, manager, id, lines);
    }

    @Override
    public void onEnabled(Context context) {
        ClockUpdater.reschedule(context);
    }

    @Override
    public void onDisabled(Context context) {
        ClockUpdater.reschedule(context);
    }
}
