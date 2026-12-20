package mohsin.clock.resizeable;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Invisible stepping stone for taps on the widget: it is OUR activity (so the launcher may always
 * start it), and from here we open the phone's clock app, trying several ways until one works.
 */
public class ClickActivity extends Activity {

    private static final String[] CLOCK_PACKAGES = {
            "com.android.deskclock", "com.google.android.deskclock", "com.sec.android.app.clockpackage",
            "com.huawei.android.deskclock", "com.oneplus.deskclock", "com.coloros.alarmclock",
            "com.oplus.alarmclock", "com.vivo.alarmclock", "com.asus.deskclock", "com.motorola.blur.alarmclock"
    };

    static final String EXTRA_CALENDAR = "calendar";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (getIntent().getBooleanExtra(EXTRA_CALENDAR, false)) openCalendar(); else openClock();
        finish();
    }

    private void openCalendar() {
        Intent[] tries = {
                Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
                new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("content://com.android.calendar/time/"
                        + System.currentTimeMillis()))
        };
        for (Intent i : tries) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
        Toast.makeText(this, "Calendar app not found", Toast.LENGTH_SHORT).show();
    }

    private void openClock() {
        PackageManager pm = getPackageManager();
        List<Intent> tries = new ArrayList<>();

        for (String pkg : CLOCK_PACKAGES) {
            Intent l = pm.getLaunchIntentForPackage(pkg);
            if (l != null) tries.add(l);
        }

        Intent alarms = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
        if (alarms.resolveActivity(pm) != null) tries.add(alarms);

        // any launcher app that looks like a clock / alarm app
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo ri : pm.queryIntentActivities(main, 0)) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            String name = (pkg + " " + ri.loadLabel(pm)).toLowerCase(Locale.ROOT);
            if (name.contains("clock") || name.contains("alarm")) {
                tries.add(new Intent(main).setClassName(pkg, ri.activityInfo.name));
            }
        }

        for (Intent i : tries) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignored) { }
        }
        Toast.makeText(this, "Clock app not found", Toast.LENGTH_SHORT).show();
    }
}
