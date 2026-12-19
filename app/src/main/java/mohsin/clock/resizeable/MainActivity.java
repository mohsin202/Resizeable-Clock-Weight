package mohsin.clock.resizeable;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        TextView t = new TextView(this);
        t.setText(R.string.how_to);
        t.setTextSize(18f);
        t.setGravity(Gravity.CENTER);
        t.setPadding(64, 160, 64, 64);
        setContentView(t);
    }
}
