package local.dashboard;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

/** Date and time pickers the choice above, the grids below. */
final class DateTimePopup {
    private DateTimePopup() { }

    static void date(Activity activity,LocalDate initial,Consumer<LocalDate> picked) {
        LocalDate[] chosen={initial};
        YearMonth[] month={YearMonth.from(initial)};
        LinearLayout side=column(activity), grid=column(activity);
        TextView large=Popup.text(activity,"",Type.HEADLINE,Md.ON_SURFACE);
        TextView monthName=Popup.text(activity,"",Type.TITLE,Md.ON_SURFACE_VARIANT);
        Runnable[] draw=new Runnable[1];
        draw[0]=()->{
            large.setText(chosen[0].format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy",Locale.ENGLISH)));
            monthName.setText(month[0].format(DateTimeFormatter.ofPattern("MMMM yyyy",Locale.ENGLISH)));
            grid.removeAllViews();
            LinearLayout names=new LinearLayout(activity);
            for(String day:new String[]{"Mo","Tu","We","Th","Fr","Sa","Su"}) {
                TextView name=Popup.text(activity,day,Type.BODY,Md.ON_SURFACE_VARIANT); name.setGravity(Gravity.CENTER);
                names.addView(name,new LinearLayout.LayoutParams(0,dp(activity,24),1));
            }
            grid.addView(names);
            int blank=month[0].atDay(1).getDayOfWeek().getValue()-1;
            for(int week=0;week<6;week++) {
                LinearLayout line=new LinearLayout(activity);
                for(int weekday=0;weekday<7;weekday++) {
                    int day=week*7+weekday-blank+1;
                    if(day<1 || day>month[0].lengthOfMonth()) { line.addView(new View(activity),cell(activity,40)); continue; }
                    LocalDate date=month[0].atDay(day);
                    line.addView(Popup.button(activity,String.valueOf(day),date.equals(chosen[0])?Popup.FILLED:Popup.PLAIN,
                        ()->{ chosen[0]=date; draw[0].run(); }),cell(activity,40));
                }
                grid.addView(line);
            }
        };
        side.addView(large,new LinearLayout.LayoutParams(-1,dp(activity,36)));
        side.addView(monthName,new LinearLayout.LayoutParams(-1,dp(activity,28)));
        LinearLayout arrows=new LinearLayout(activity);
        arrows.addView(Popup.button(activity,"‹",Popup.TONAL,()->{ month[0]=month[0].minusMonths(1); draw[0].run(); }),cell(activity,44));
        arrows.addView(Popup.button(activity,"›",Popup.TONAL,()->{ month[0]=month[0].plusMonths(1); draw[0].run(); }),cell(activity,44));
        side.addView(arrows);
        draw[0].run();
        show(activity,"Choose date",side,grid,()->picked.accept(chosen[0]));
    }

    private static void show(Activity activity,String title,View side,View grid,Runnable set) {
        LinearLayout body=new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL); body.addView(side,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout.LayoutParams rest=new LinearLayout.LayoutParams(-1,-2); rest.setMargins(0,dp(activity,8),0,0);
        body.addView(grid,rest);
        Popup.show(activity,title,body,640,Popup.close("Cancel"),Popup.run("Set",Popup.FILLED,set));
    }

    private static LinearLayout column(Activity activity) {
        LinearLayout column=new LinearLayout(activity); column.setOrientation(LinearLayout.VERTICAL); return column;
    }
    private static LinearLayout.LayoutParams cell(Activity activity,int height) {
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(activity,height),1);
        size.setMargins(dp(activity,1),dp(activity,1),dp(activity,1),dp(activity,1));
        return size;
    }
    private static int dp(Activity activity,float value) { return Math.round(value*activity.getResources().getDisplayMetrics().density); }
}
