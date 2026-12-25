package local.dashboard;

import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;

import androidx.appcompat.app.AppCompatActivity;

/** COBIT, the Contractor Billing Tool: item lists with rates, measurement books and bills before taxes. */
public final class CobitActivity extends AppCompatActivity {
    private CobitView cobit;

    @Override protected void onCreate(Bundle state) {
        Look.before(this); super.onCreate(state); Md.init(this); Look.apply(this); edges();
        cobit=new CobitView(this);
        FrameLayout screen=new FrameLayout(this); screen.setBackgroundColor(Md.SURFACE); FrameLayout.LayoutParams page=new FrameLayout.LayoutParams(-1,-1); page.topMargin=above; screen.addView(cobit,page);
        FrameLayout.LayoutParams foot=new FrameLayout.LayoutParams(-1,dp(Popup.BAR),Gravity.BOTTOM); foot.setMargins(dp(Md.GAP),0,dp(Md.GAP),dp(Md.edge)); screen.addView(cobit.navigation(),foot);
        setContentView(screen);
        if(Vault.lost(this)) screen.post(()->Popup.show(this,"This phone has lost its key",Popup.text(this,"Bills, clients and item lists are kept encrypted, and the phone no longer has the key to them, as can happen when its security is reset. Restore them from the last backup in Downloads/COBIT, under More, Settings.",Type.TITLE,Md.ON_SURFACE),600,Popup.close("Close")));
        // Not again when Android brings the screen back.
        if(state==null) opened(getIntent()); else cobit.resume(state.getString("place",""));
    }
    /** The page reaches under the phone's own bars; only its top bar keeps clear of the clock. */
    private int above;
    private void edges() {
        int under;
        if(Build.VERSION.SDK_INT>=30) { android.graphics.Insets in=getWindowManager().getCurrentWindowMetrics().getWindowInsets().getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars() | android.view.WindowInsets.Type.displayCutout()); above=in.top; under=in.bottom; }
        else { above=system("status_bar_height"); under=system("navigation_bar_height"); }
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(),false); getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0); if(Build.VERSION.SDK_INT>=29) getWindow().setNavigationBarContrastEnforced(false);
        Md.edge=Math.round(under/getResources().getDisplayMetrics().density)+4; Md.below=Md.edge+Popup.BAR+Md.GAP;
    }
    private int system(String name) { int id=getResources().getIdentifier(name,"dimen","android"); return id==0?0:getResources().getDimensionPixelSize(id); }
    private int dp(float value) { return Math.round(value*getResources().getDisplayMetrics().density); }

    @Override public void onConfigurationChanged(android.content.res.Configuration now) { super.onConfigurationChanged(now); Look.follow(this); }
    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); Look.follow(this); }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putString("place",cobit.kept()); }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); opened(intent); }
    /** A file that another app opened with COBIT or shared to it. */
    private void opened(Intent intent) {
        if((intent.getFlags()&Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)!=0) return;
        android.net.Uri file=Intent.ACTION_VIEW.equals(intent.getAction())?intent.getData():Intent.ACTION_SEND.equals(intent.getAction())?intent.getParcelableExtra(Intent.EXTRA_STREAM):null;
        if(file!=null && "content".equals(file.getScheme())) cobit.measured(file);
    }

    @Override protected void onStart() { super.onStart(); cobit.started(true); DailyBackup.run(this); }
    @Override protected void onStop() { cobit.started(false); DailyBackup.run(this); super.onStop(); }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(result!=RESULT_OK || data==null || data.getData()==null) return;
        if(request==CobitView.PICTURE) cobit.picked(data.getData());
        if(request==CobitView.BACKUP) cobit.restore(data.getData());
        if(request==CobitView.MEASURED) cobit.measured(data.getData());
        if(request==CobitView.DRIVE) cobit.connect(data.getData());
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] results) { super.onRequestPermissionsResult(request,names,results); if(request==Site.ASK) cobit.answered(); }
    /** Leaves the app open behind, so that it comes back at the same place. */
    @Override public void onBackPressed() { if(!cobit.back()) moveTaskToBack(true); }
}
