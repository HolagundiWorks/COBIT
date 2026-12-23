package local.dashboard;

import androidx.core.graphics.PathParser;

/** COBIT's own logo, drawn to the measurements of ARLU's. The PC's page and the app icon have the same shapes. */
final class CobitBrand {
    static final int ACCENT=Md.PRIMARY, PRINTED=0xff0f62fe;
    static final Logo LOGO=new Logo(527.6f,path("M467.6 0H527.6V52.5H515.2V12.5H467.6Z"),
        path("M88 40.5H43.25A43.25 43.25 0 0 0 43.25 127H88V113H43.25A29.25 29.25 0 0 1 43.25 54.5H88Z"),
        path("M157.25 40.5H174.75A43.25 43.25 0 0 1 174.75 127H157.25A43.25 43.25 0 0 1 157.25 40.5ZM157.25 54.5A29.25 29.25 0 0 0 157.25 113H174.75A29.25 29.25 0 0 0 174.75 54.5Z"),
        path("M248 40.5H303A25.125 25.125 0 0 1 303 90.75H248V76.75H303A11.125 11.125 0 0 0 303 54.5H248Z"),
        path("M248 76.75H306A25.125 25.125 0 0 1 306 127H248ZM262 90.75V113H306A11.125 11.125 0 0 0 306 90.75Z"),
        path("M358 40.5H372V127H358Z"),path("M398 40.5H482V54.5H447V127H433V54.5H398Z"));

    private CobitBrand() { }

    private static android.graphics.Path path(String data) { return PathParser.createPathFromPathData(data); }

    static final String DEVELOPER="HolagundiWorks", SITE="https://github.com/HolagundiWorks/COBIT";
    static String version(android.content.Context context) {
        try { return context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionName; } catch(android.content.pm.PackageManager.NameNotFoundException impossible) { return ""; }
    }
}
