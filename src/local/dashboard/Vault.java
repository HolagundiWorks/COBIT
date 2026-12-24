package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * What the user has entered, encrypted in the app's storage. Each value is sealed with a key that is itself sealed by one
 * in the phone's own key store, which never gives that one out: a copy of the files is of no use without this phone.
 * It is used like any other SharedPreferences. Data from before it was there is taken over the first time it is asked for.
 */
final class Vault {
    private static final String KEYS="vault", ALIAS="vault";
    private static final Map<String,SharedPreferences> OPEN=new HashMap<>();
    private static SecretKey key;

    private Vault() { }

    static synchronized SharedPreferences open(Context any,String name) {
        SharedPreferences ready=OPEN.get(name); if(ready!=null) return ready;
        Context context=any.getApplicationContext()==null?any:any.getApplicationContext();
        SharedPreferences plain=context.getSharedPreferences(name,Context.MODE_PRIVATE),keys=context.getSharedPreferences(KEYS,Context.MODE_PRIVATE);
        if(key==null) {
            try { key=key(keys); }
            catch(GeneralSecurityException | IOException | RuntimeException error) {
                // Nothing sealed yet: the phone cannot keep a key, and the data stays as Android protects it by itself.
                if(!keys.contains("key")) { Log.w("Vault","This phone cannot keep a key",error); return plain; }
                // Not to go on with empty stores, which would hide everything and then be written over it.
                throw new IllegalStateException("The phone's key store does not answer",error);
            }
        }
        SharedPreferences file=context.getSharedPreferences(name+"-sealed"+keys.getInt("generation",0),Context.MODE_PRIVATE);
        Safe safe=new Safe(name,file,key);
        Map<String,?> old=plain.getAll();
        if(!old.isEmpty()) {
            // The old copy goes only after the new one was read back from the file and is the same.
            if(!safe.fill(old) || !new Safe(name,file,key).getAll().equals(old)) { Log.w("Vault","Could not take over "+name); return plain; }
            plain.edit().clear().commit(); context.deleteSharedPreferences(name);
        }
        OPEN.put(name,safe);
        return safe;
    }

    /** True once after the phone has lost its key, as some do when their security is reset: what was sealed cannot be read again. */
    static synchronized boolean lost(Context context) {
        SharedPreferences keys=context.getSharedPreferences(KEYS,Context.MODE_PRIVATE); boolean lost=keys.getBoolean("lost",false);
        if(lost) keys.edit().remove("lost").apply();
        return lost;
    }

    private static SecretKey key(SharedPreferences keys) throws GeneralSecurityException, IOException {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        String wrapped=keys.getString("key",null);
        if(wrapped!=null) {
            GeneralSecurityException last=null;
            // Key stores fail now and then without having lost anything.
            for(int go=0;go<4 && store.containsAlias(ALIAS);go++) try {
                byte[] whole=java.util.Base64.getDecoder().decode(wrapped); Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE,(SecretKey)store.getKey(ALIAS,null),new GCMParameterSpec(128,whole,0,12));
                return new SecretKeySpec(cipher.doFinal(whole,12,whole.length-12),"AES");
            } catch(KeyPermanentlyInvalidatedException gone) { last=null; break; }
            catch(GeneralSecurityException error) { last=error; try { Thread.sleep(150); } catch(InterruptedException stop) { Thread.currentThread().interrupt(); } }
            if(last!=null) throw last;
            // The sealed files stay where they are, and new ones are begun beside them.
            Log.w("Vault","The phone has lost the key");
            keys.edit().remove("key").putInt("generation",keys.getInt("generation",0)+1).putBoolean("lost",true).commit();
        }
        KeyGenerator maker=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        maker.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,maker.generateKey());
        byte[] fresh=Crypt.random(32),sealed=cipher.doFinal(fresh),iv=cipher.getIV(),whole=new byte[12+sealed.length];
        System.arraycopy(iv,0,whole,0,12); System.arraycopy(sealed,0,whole,12,sealed.length);
        if(!keys.edit().putString("key",java.util.Base64.getEncoder().encodeToString(whole)).commit()) throw new IOException("The key was not stored");
        return new SecretKeySpec(fresh,"AES");
    }

    /** One store: open in memory, sealed in its file. */
    private static final class Safe implements SharedPreferences {
        private final String name; private final SharedPreferences file; private final SecretKey key;
        private final Map<String,Object> values=new HashMap<>();

        Safe(String name,SharedPreferences file,SecretKey key) {
            this.name=name; this.file=file; this.key=key;
            // A damaged one is passed over; it stays in the file and hides no other.
            for(Map.Entry<String,?> one:file.getAll().entrySet()) try { values.put(one.getKey(),value(Crypt.open(key,about(one.getKey()),(String)one.getValue()))); }
            catch(GeneralSecurityException | JSONException | RuntimeException error) { Log.w("Vault","Could not open "+name+"/"+one.getKey(),error); }
        }
        private String about(String entry) { return name+"/"+entry; }

        @SuppressWarnings("unchecked")
        boolean fill(Map<String,?> from) {
            Change change=new Change(); change.clear(); change.set.putAll(from); return change.write(true);
        }

        private static String text(Object value) {
            if(value instanceof String) return "s"+value;
            if(value instanceof Boolean) return "b"+value;
            if(value instanceof Integer) return "i"+value;
            if(value instanceof Long) return "l"+value;
            if(value instanceof Float) return "f"+value;
            return "S"+new JSONArray((Set<?>)value);
        }
        private static Object value(String text) throws JSONException {
            String rest=text.substring(1);
            switch(text.charAt(0)) {
                case 's': return rest;
                case 'b': return Boolean.valueOf(rest);
                case 'i': return Integer.valueOf(rest);
                case 'l': return Long.valueOf(rest);
                case 'f': return Float.valueOf(rest);
                default: Set<String> set=new HashSet<>(); JSONArray all=new JSONArray(rest); for(int i=0;i<all.length();i++) set.add(all.getString(i)); return set;
            }
        }

        private synchronized Object get(String entry,Object none) { Object value=values.get(entry); return value==null?none:value; }
        @Override public synchronized Map<String,?> getAll() { return new HashMap<>(values); }
        @Override public String getString(String entry,String none) { return (String)get(entry,none); }
        @SuppressWarnings("unchecked") @Override public Set<String> getStringSet(String entry,Set<String> none) { Object set=get(entry,none); return set==null?null:Collections.unmodifiableSet((Set<String>)set); }
        @Override public int getInt(String entry,int none) { return (Integer)get(entry,none); }
        @Override public long getLong(String entry,long none) { return (Long)get(entry,none); }
        @Override public float getFloat(String entry,float none) { return (Float)get(entry,none); }
        @Override public boolean getBoolean(String entry,boolean none) { return (Boolean)get(entry,none); }
        @Override public synchronized boolean contains(String entry) { return values.containsKey(entry); }
        @Override public Editor edit() { return new Change(); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { throw new UnsupportedOperationException(); }
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) { }

        private final class Change implements Editor {
            final Map<String,Object> set=new HashMap<>(); private boolean clear;
            private Editor put(String entry,Object value) { set.put(entry,value); return this; }
            @Override public Editor putString(String entry,String value) { return put(entry,value); }
            @Override public Editor putStringSet(String entry,Set<String> value) { return put(entry,value==null?null:new HashSet<>(value)); }
            @Override public Editor putInt(String entry,int value) { return put(entry,value); }
            @Override public Editor putLong(String entry,long value) { return put(entry,value); }
            @Override public Editor putFloat(String entry,float value) { return put(entry,value); }
            @Override public Editor putBoolean(String entry,boolean value) { return put(entry,value); }
            @Override public Editor remove(String entry) { return put(entry,null); }
            @Override public Editor clear() { clear=true; return this; }
            @Override public boolean commit() { return write(true); }
            @Override public void apply() { write(false); }

            boolean write(boolean wait) {
                synchronized(Safe.this) {
                    Editor edit=file.edit(); Map<String,Object> now=clear?new HashMap<>():new HashMap<>(values);
                    if(clear) for(String entry:values.keySet()) edit.remove(entry);
                    try {
                        for(Map.Entry<String,Object> one:set.entrySet()) {
                            if(one.getValue()==null) { now.remove(one.getKey()); edit.remove(one.getKey()); continue; }
                            now.put(one.getKey(),one.getValue()); edit.putString(one.getKey(),Crypt.seal(key,about(one.getKey()),text(one.getValue())));
                        }
                    } catch(GeneralSecurityException error) {
                        // Nothing of this change is kept, rather than kept unsealed.
                        if(!wait) throw new IllegalStateException(error);
                        Log.w("Vault","Could not seal "+name,error); return false;
                    }
                    values.clear(); values.putAll(now); set.clear(); clear=false;
                    if(wait) return edit.commit();
                    edit.apply(); return true;
                }
            }
        }
    }
}
