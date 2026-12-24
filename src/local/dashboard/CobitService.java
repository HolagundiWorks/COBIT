package local.dashboard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

import java.io.IOException;

/** Keeps the page for the PC reachable while another app or a dark screen is in front. Ends by itself when long unused. */
public final class CobitService extends Service {
    private static final long IDLE=2*60*60*1000L;
    private static CobitWeb web;
    /** Told on the main thread when the server starts, stops, or its code changes. */
    static Runnable watcher=()->{};

    static CobitWeb running() { return web; }
    static void start(Context context) { context.startForegroundService(new Intent(context,CobitService.class)); }
    static void stop(Context context) { context.stopService(new Intent(context,CobitService.class)); }

    private final Handler main=new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock awake;
    private WifiManager.WifiLock wifi;
    private final Runnable check=new Runnable() {
        @Override public void run() { if(web!=null && System.currentTimeMillis()-web.lastUse>IDLE) stopSelf(); else main.postDelayed(this,60000); }
    };

    @Override public int onStartCommand(Intent intent,int flags,int id) {
        NotificationManager notices=getSystemService(NotificationManager.class);
        notices.createNotificationChannel(new NotificationChannel("pc","Use on PC",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,CobitActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"pc").setSmallIcon(getResources().getIdentifier("ic_receipt","drawable",getPackageName()))
            .setContentTitle("COBIT is open to your PC").setContentText("Tap to see the address or to stop").setContentIntent(open).build());
        if(web!=null) return START_NOT_STICKY;
        Md.init(this);
        try { web=new CobitWeb(this,()->main.post(()->watcher.run())); }
        catch(IOException error) { android.util.Log.w("Cobit","Could not start",error); stopSelf(); return START_NOT_STICKY; }
        awake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"cobit:pc"); awake.acquire();
        wifi=((WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF,"cobit:pc"); wifi.acquire();
        main.postDelayed(check,60000);
        watcher.run();
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        main.removeCallbacks(check);
        if(web!=null) { web.stop(); web=null; DailyBackup.run(this); }
        if(awake!=null) awake.release();
        if(wifi!=null) wifi.release();
        watcher.run();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent) { return null; }
}
