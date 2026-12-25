package local.dashboard;

/**
 * The design tokens of the AORMS Universal Design Standard, on IBM Carbon's palette. Every colour on a screen comes from
 * here, through the roles in Md. The same class is in ARLU, ARTO, COBIT and ACAL, so change it in all of them.
 */
final class Tokens {
    static final String VERSION="1.0";

    // Carbon's palette, by its own names.
    static final int BLACK=0xff000000, WHITE=0xffffffff, GRAY_10=0xfff4f4f4, GRAY_20=0xffe0e0e0, GRAY_30=0xffc6c6c6, GRAY_40=0xffa8a8a8,
        GRAY_50=0xff8d8d8d, GRAY_60=0xff6f6f6f, GRAY_70=0xff525252, GRAY_80=0xff393939, GRAY_90=0xff262626, GRAY_100=0xff161616;
    static final int COOL_60=0xff697077, COOL_70=0xff4d5358, COOL_80=0xff343a3f, COOL_90=0xff21272a;
    static final int BLUE_10=0xffedf5ff, BLUE_20=0xffd0e2ff, BLUE_40=0xff78a9ff, BLUE_50=0xff4589ff, BLUE_60=0xff0f62fe, BLUE_70=0xff0043ce, BLUE_80=0xff002d9c;
    static final int RED_40=0xffff8389, RED_50=0xfffa4d56, RED_60=0xffda1e28, GREEN_40=0xff42be65, GREEN_50=0xff24a148, GREEN_60=0xff198038;
    static final int YELLOW_10=0xfffcf4d6, YELLOW_20=0xfffddc69, YELLOW_30=0xfff1c21b, YELLOW_40=0xffd2a106, YELLOW_50=0xffb28600, YELLOW_60=0xff8e6a00, YELLOW_90=0xff302400;
    static final int ORANGE_40=0xffff832b, ORANGE_60=0xffba4e00, TEAL_20=0xff9ef0f0, TEAL_30=0xff3ddbd9, TEAL_60=0xff007d79, TEAL_80=0xff004144, PURPLE_40=0xffbe95ff, PURPLE_60=0xff8a3ffc;
    /** Behind a panel that waits for an answer. */
    static final int OVERLAY=0x99000000;

    /** The one theme: Carbon's White. */
    static final Tokens LIGHT=new Tokens();

    /** The page, a card on it, a control on either, and a selected or secondary control. */
    final int background,layer,field,raised;
    final int text,textSecondary,textOnColor=WHITE,border,borderStrong;
    /** Links and what is chosen; the fill of the one main action; the ring of a focused control; the fill behind a chosen item. */
    final int link,action=BLUE_60,focus,highlight;
    /** The accent of the logo, and a fill of it that carries text. */
    final int accent,accentFill;
    /** For icons and marks, which always stand beside words. */
    final int error,success,warning=YELLOW_30,info;
    /** The same meanings, dark enough to be read as words. */
    final int successText,warningText,cautionText,noticeFill;
    final int press;

    private Tokens() {
        background=WHITE; layer=GRAY_10; field=GRAY_20; raised=0xffd1d1d1;
        text=GRAY_100; textSecondary=GRAY_70; border=GRAY_30; borderStrong=GRAY_50;
        link=BLUE_60; focus=BLUE_60; highlight=BLUE_20;
        accent=TEAL_60; accentFill=TEAL_20;
        error=RED_60; success=GREEN_50; info=BLUE_70;
        successText=GREEN_60; warningText=YELLOW_60; cautionText=ORANGE_60; noticeFill=YELLOW_10;
        press=0x24000000;
    }

    /** The share of this colour's own strength, 0 to 255. */
    static int faint(int color,int alpha) { return color&0x00ffffff|alpha<<24; }

    /** How far two colours stand apart by WCAG 2.2, from 1 to 21. */
    static double contrast(int one,int other) {
        double a=light(one),b=light(other); return (Math.max(a,b)+.05)/(Math.min(a,b)+.05);
    }
    private static double light(int color) { return .2126*part(color>>16)+.7152*part(color>>8)+.0722*part(color); }
    private static double part(int value) { double share=(value&255)/255.0; return share<=.04045?share/12.92:Math.pow((share+.055)/1.055,2.4); }
}
