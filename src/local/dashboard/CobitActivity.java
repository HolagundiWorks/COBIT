package local.dashboard;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

/** COBIT, the Contractor Billing Tool: item lists with rates, measurement books and bills before taxes. */
public final class CobitActivity extends SuiteActivity {
    private CobitView cobit;

    @Override protected void onCreate(Bundle state) {
        // Carbon's primary button, the same as on the PC's page.
        Md.action=0xff0f62fe; Md.onAction=0xffffffff;
        super.onCreate(state);
    }

    @Override String title() { return ""; }
    /** COBIT has a brand of its own. */
    @Override void mark(TextView title) { CobitBrand.LOGO.title(title,CobitBrand.ACCENT); }
    @Override View middle() { cobit=new CobitView(this); return cobit.tabs(); }
    @Override View content() { return cobit; }

    @Override protected void onStart() { super.onStart(); cobit.started(true); }
    @Override protected void onStop() { cobit.started(false); super.onStop(); }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null) return;
        if(request==CobitView.PICTURE) cobit.picked(data.getData());
        if(request==CobitView.BACKUP) cobit.restore(data.getData());
    }
    @Override public void onBackPressed() { if(!cobit.back()) super.onBackPressed(); }
}
