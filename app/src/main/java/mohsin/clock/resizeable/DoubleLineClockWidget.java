package mohsin.clock.resizeable;

/** Two lines: 02 on top, 15 below */
public class DoubleLineClockWidget extends ClockWidgetBase {
    public DoubleLineClockWidget() {
        super(R.layout.widget_double, "00", 2, R.id.clock_hour, R.id.clock_minute);
    }
}
