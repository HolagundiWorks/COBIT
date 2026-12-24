package local.dashboard;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.SystemClock;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Log;

import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.PublicKey;

/** Where the phone is while measurements are taken, and the key that vouches for it. Nothing of it leaves the phone but in the measurements. The same class is in both apps, so change it in both. */
final class Site implements LocationListener {
    static final int ASK=21;
    private static final int NEAR=100; private static final long FRESH=90_000L;
    private static final String KEY="site-seal",ON="gps-on";
    private final Activity activity; private final Runnable changed; private final LocationManager places;
    private Location here; private boolean listening;

    Site(Activity activity,Runnable changed) { this.activity=activity; this.changed=changed; places=(LocationManager)activity.getSystemService(Context.LOCATION_SERVICE); }

    boolean allowed() { return activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED; }
    boolean on() { return activity.getSharedPreferences("gps",Context.MODE_PRIVATE).getBoolean(ON,false) && allowed(); }
    /** Turning it on asks for the permission first; the activity passes the answer to `answered`. */
    void turn(boolean on) {
        activity.getSharedPreferences("gps",Context.MODE_PRIVATE).edit().putBoolean(ON,on).apply();
        if(on && !allowed()) activity.requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},ASK);
        else { listen(on); changed.run(); }
    }
    void answered() { if(allowed()) listen(true); else turn(false); changed.run(); }

    /** Follows the phone's place only while measurements are on show. */
    void listen(boolean wanted) {
        if(!wanted || !on()) { if(listening) places.removeUpdates(this); listening=false; if(!on()) here=null; return; }
        if(listening) return;
        try {
            for(String from:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER}) if(places.getAllProviders().contains(from)) { places.requestLocationUpdates(from,3000,0,this); listening=true; }
        } catch(SecurityException | IllegalArgumentException no) { Log.w("Site","No location",no); }
    }

    private static long age(Location place) { return (SystemClock.elapsedRealtimeNanos()-place.getElapsedRealtimeNanos())/1_000_000L; }
    private boolean good() { return here!=null && age(here)<FRESH && here.hasAccuracy() && here.getAccuracy()<=NEAR; }
    /** What to say beside the measurements. */
    String state() {
        if(!on()) return "GPS off";
        boolean open=false; for(String from:places.getProviders(true)) open|=!from.equals(LocationManager.PASSIVE_PROVIDER);
        return !open?"Location is off on this phone":good()?"GPS ±"+Math.max(1,Math.round(here.getAccuracy()))+" m":"Finding GPS…";
    }

    /** Null while the place is not known well enough. */
    Seal seal(String of,String item,String[] cells) {
        if(!on() || !good()) return null;
        try {
            KeyStore store=KeyStore.getInstance("AndroidKeyStore"); store.load(null);
            if(!store.containsAlias(KEY)) {
                KeyPairGenerator maker=KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC,"AndroidKeyStore");
                maker.initialize(new KeyGenParameterSpec.Builder(KEY,KeyProperties.PURPOSE_SIGN).setDigests(KeyProperties.DIGEST_SHA256).build()); maker.generateKeyPair();
            }
            PublicKey known=store.getCertificate(KEY).getPublicKey();
            return Seal.make((PrivateKey)store.getKey(KEY,null),known,of,item,cells,here.getLatitude(),here.getLongitude(),Math.max(1,Math.round(here.getAccuracy())),System.currentTimeMillis());
        } catch(java.security.GeneralSecurityException | java.io.IOException | RuntimeException error) { Log.w("Site","Could not seal a measurement",error); return null; }
    }

    @Override public void onLocationChanged(Location place) {
        // A place made up by another app is not one.
        if(place.isFromMockProvider()) return;
        String before=state();
        if(here==null || age(here)>15_000L || place.getAccuracy()<=here.getAccuracy()) here=place;
        if(!state().equals(before)) changed.run();
    }
    @Override public void onStatusChanged(String provider,int status,Bundle extras) { }
    @Override public void onProviderEnabled(String provider) { changed.run(); }
    @Override public void onProviderDisabled(String provider) { changed.run(); }
}
