package local.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;

/** COBIT, the Contractor Billing Tool: item lists with rates, measurement books and bills before taxes. */
public final class CobitActivity extends AppCompatActivity {
    private CobitView cobit;

    @Override protected void onCreate(Bundle state) {
        // Carbon's primary button, the same as on the PC's page.
        Md.action=0xff0f62fe; Md.onAction=0xffffffff;
        super.onCreate(state);
        Md.init(this); cobit=new CobitView(this);
        LinearLayout screen=new LinearLayout(this); screen.setOrientation(LinearLayout.VERTICAL); screen.setBackgroundColor(Md.SURFACE);
        screen.addView(cobit,new LinearLayout.LayoutParams(-1,0,1)); screen.addView(cobit.navigation(),new LinearLayout.LayoutParams(-1,Math.round(64*getResources().getDisplayMetrics().density)));
        setContentView(screen);
    }

    @Override protected void onStart() { super.onStart(); cobit.started(true); DailyBackup.run(this); }
    @Override protected void onStop() { cobit.started(false); DailyBackup.run(this); super.onStop(); }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null) return;
        if(request==CobitView.PICTURE) cobit.picked(data.getData());
        if(request==CobitView.BACKUP) cobit.restore(data.getData());
        if(request==CobitView.DRIVE) cobit.connect(data.getData());
    }
    /** Leaves the app open behind, so that it comes back at the same place. */
    @Override public void onBackPressed() { if(!cobit.back()) moveTaskToBack(true); }
}
