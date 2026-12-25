package local.dashboard;

/** The type scale, in sp, shared by every screen and dialog: one step under Material 3's, set in one light face. */
final class Type {
    static final float CAPTION=11;   // labels, hints, secondary details
    static final float BODY=13;      // list items and values
    static final float HEADER=13;    // buttons, and the screen's top line
    static final float TITLE=14;     // section titles, and words to be read at length
    static final float HEADLINE=18;  // a page's name, or a section's one standout value
    static final float DISPLAY=24;   // large readings: temperature, AQI, results

    private Type() { }
}
