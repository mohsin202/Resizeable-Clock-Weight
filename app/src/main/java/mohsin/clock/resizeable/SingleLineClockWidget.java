package mohsin.clock.resizeable;

/** One line: 02:15 */
public class SingleLineClockWidget extends ClockWidgetBase {
    public SingleLineClockWidget() {
        super(R.layout.widget_single, "00:00", 1, R.id.clock);
    }
}
