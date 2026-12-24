package local.dashboard;

/** The one type scale, in sp, shared by every screen and dialog, from the AORMS Universal Design Standard. IBM Plex Sans for words, IBM Plex Mono for figures. */
final class Type {
    static final float CAPTION=12;   // labels, hints, secondary details
    static final float BODY=14;      // list items and values
    static final float HEADER=14;    // buttons, and the screen's top line
    static final float TITLE=16;     // section titles, and words to be read at length
    static final float HEADLINE=20;  // a page's name, or a section's one standout value
    static final float DISPLAY=28;   // large readings: temperature, AQI, results

    private Type() { }
}
