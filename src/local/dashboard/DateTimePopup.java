package local.dashboard;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

/** Date and time pickers: the choice over the grids, or beside them on a screen held sideways. */
final class DateTimePopup {
    private DateTimePopup() { }

    static void date(Activity activity,LocalDate initial,Consumer<LocalDate> picked) {
        LocalDate[] chosen={initial};
        YearMonth[] month={YearMonth.from(initial)};
        LinearLayout side=column(activity), grid=column(activity);
        TextView large=Popup.text(activity,"",Md.upright(activity)?Type.HEADLINE:Type.DISPLAY,Md.ON_SURFACE);
        TextView monthName=Popup.text(activity,"",Type.TITLE,Md.ON_SURFACE_VARIANT);
        Runnable[] draw=new Runnable[1];
        draw[0]=()->{
            large.setText(chosen[0].format(DateTimeFormatter.ofPattern(Md.upright(activity)?"EEE, d MMM yyyy":"EEE\nd MMM yyyy",Locale.ENGLISH)));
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
        side.addView(large,high(activity));
        side.addView(monthName,new LinearLayout.LayoutParams(-1,dp(activity,28)));
        LinearLayout arrows=new LinearLayout(activity);
        arrows.addView(Popup.button(activity,"‹",Popup.TONAL,()->{ month[0]=month[0].minusMonths(1); draw[0].run(); }),cell(activity,44));
        arrows.addView(Popup.button(activity,"›",Popup.TONAL,()->{ month[0]=month[0].plusMonths(1); draw[0].run(); }),cell(activity,44));
        side.addView(arrows);
        draw[0].run();
        show(activity,"Choose date",side,grid,()->picked.accept(chosen[0]));
    }

    static void time(Activity activity,LocalTime initial,Consumer<LocalTime> picked) {
        LocalTime[] chosen={initial.withSecond(0).withNano(0)};
        LinearLayout side=column(activity), grids=new LinearLayout(activity);
        TextView large=Popup.text(activity,"",Md.upright(activity)?Type.HEADLINE:Type.DISPLAY,Md.ON_SURFACE);
        Runnable[] draw=new Runnable[1];
        draw[0]=()->{
            large.setText(chosen[0].format(DateTimeFormatter.ofPattern("h:mm a",Locale.ENGLISH)));
            grids.removeAllViews();
            int hour=chosen[0].getHour(), half=hour/12;
            String[] hours=new String[12], minutes=new String[12];
            for(int i=0;i<12;i++) { hours[i]=String.valueOf(i==0?12:i); minutes[i]=String.format(Locale.ENGLISH,":%02d",i*5); }
            grids.addView(choices(activity,"Hour",hours,hour%12,i->{ chosen[0]=chosen[0].withHour(half*12+i); draw[0].run(); }),
                new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1); right.setMargins(dp(activity,20),0,0,0);
            int minute=chosen[0].getMinute();
            grids.addView(choices(activity,"Minute",minutes,minute%5==0?minute/5:-1,i->{ chosen[0]=chosen[0].withMinute(i*5); draw[0].run(); }),right);
        };
        side.addView(large,high(activity));
        LinearLayout halves=new LinearLayout(activity);
        for(int i=0;i<2;i++) {
            int half=i;
            halves.addView(Popup.button(activity,i==0?"AM":"PM",Popup.TONAL,
                ()->{ chosen[0]=chosen[0].withHour(chosen[0].getHour()%12+half*12); draw[0].run(); }),cell(activity,44));
        }
        side.addView(halves);
        LinearLayout steps=new LinearLayout(activity);
        steps.addView(Popup.button(activity,"−1 min",Popup.TONAL,()->{ chosen[0]=chosen[0].minusMinutes(1); draw[0].run(); }),cell(activity,44));
        steps.addView(Popup.button(activity,"+1 min",Popup.TONAL,()->{ chosen[0]=chosen[0].plusMinutes(1); draw[0].run(); }),cell(activity,44));
        side.addView(steps);
        draw[0].run();
        show(activity,"Choose time",side,grids,()->picked.accept(chosen[0]));
    }

    private static void show(Activity activity,String title,View side,View grid,Runnable set) {
        LinearLayout body=new LinearLayout(activity);
        // Upright, the choice stands over the grids.
        boolean upright=Md.upright(activity); if(upright) body.setOrientation(LinearLayout.VERTICAL);
        body.addView(side,upright?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(dp(activity,200),dp(activity,264)));
        LinearLayout.LayoutParams rest=upright?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1); rest.setMargins(upright?0:dp(activity,20),upright?dp(activity,8):0,0,0);
        body.addView(grid,rest);
        Popup.show(activity,title,body,640,Popup.close("Cancel"),Popup.run("Set",Popup.FILLED,set));
    }

    private static LinearLayout choices(Activity activity,String title,String[] values,int selected,Consumer<Integer> picked) {
        LinearLayout grid=column(activity);
        grid.addView(Popup.text(activity,title,Type.BODY,Md.ON_SURFACE_VARIANT),new LinearLayout.LayoutParams(-1,dp(activity,24)));
        for(int row=0;row<4;row++) {
            LinearLayout line=new LinearLayout(activity);
            for(int i=row*3;i<row*3+3;i++) {
                int index=i;
                line.addView(Popup.button(activity,values[i],i==selected?Popup.FILLED:Popup.PLAIN,()->picked.accept(index)),cell(activity,60));
            }
            grid.addView(line);
        }
        return grid;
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

    private static LinearLayout.LayoutParams high(Activity activity) { return Md.upright(activity)?new LinearLayout.LayoutParams(-1,dp(activity,36)):new LinearLayout.LayoutParams(-1,0,1); }
}
