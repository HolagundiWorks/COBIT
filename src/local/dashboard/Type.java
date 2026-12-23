package local.dashboard;

/** The one type scale, in sp, shared by every screen and dialog. Text is Google Sans Flex, the Material typeface. */
final class Type {
    static final float CAPTION=11;   // times, hints, secondary details
    static final float BODY=13;      // list items and values
    static final float HEADER=14;    // the screen's top line
    static final float TITLE=15;     // section titles, always semibold white
    static final float HEADLINE=20;  // a section's one standout value
    static final float DISPLAY=30;   // large readings: temperature, AQI, water, results

    private Type() { }
}
