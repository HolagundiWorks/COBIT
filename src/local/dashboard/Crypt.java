package local.dashboard;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encryption with AES-256 in GCM mode, which also shows if anything was changed. `seal` works with a key; `lock` makes a
 * file that opens with a password, from which the key is worked out slowly so that guessing takes long.
 */
final class Crypt {
    private static final int IV=12, TAG=128, SALT=16, ROUNDS=200000, MOST_ROUNDS=2000000;
    private static final SecureRandom RANDOM=new SecureRandom();

    private Crypt() { }

    static byte[] random(int length) { byte[] bytes=new byte[length]; RANDOM.nextBytes(bytes); return bytes; }

    static byte[] seal(SecretKey key,String about,byte[] plain) throws GeneralSecurityException {
        byte[] iv=random(IV); Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key,new GCMParameterSpec(TAG,iv)); cipher.updateAAD(about.getBytes(StandardCharsets.UTF_8));
        byte[] sealed=cipher.doFinal(plain),whole=new byte[IV+sealed.length];
        System.arraycopy(iv,0,whole,0,IV); System.arraycopy(sealed,0,whole,IV,sealed.length);
        return whole;
    }
    /** Throws if it was sealed with another key or for something else, or was changed. */
    static byte[] open(SecretKey key,String about,byte[] whole) throws GeneralSecurityException {
        if(whole.length<IV+TAG/8) throw new GeneralSecurityException("Too short");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(TAG,whole,0,IV)); cipher.updateAAD(about.getBytes(StandardCharsets.UTF_8));
        return cipher.doFinal(whole,IV,whole.length-IV);
    }

    static String seal(SecretKey key,String about,String plain) throws GeneralSecurityException { return Base64.getEncoder().encodeToString(seal(key,about,plain.getBytes(StandardCharsets.UTF_8))); }
    static String open(SecretKey key,String about,String sealed) throws GeneralSecurityException {
        try { return new String(open(key,about,Base64.getDecoder().decode(sealed)),StandardCharsets.UTF_8); }
        catch(IllegalArgumentException damaged) { throw new GeneralSecurityException(damaged); }
    }

    // A backup under a password

    /** `app` stays readable, so that a file in the wrong app is told apart from a wrong password. */
    static String lock(String app,String password,String plain) throws GeneralSecurityException {
        byte[] salt=random(SALT);
        return "{\"app\":\""+app+"\",\"locked\":1,\"rounds\":"+ROUNDS+",\"salt\":\""+Base64.getEncoder().encodeToString(salt)+"\",\"data\":\""+seal(key(password,salt,ROUNDS),app,plain)+"\"}";
    }
    static boolean locked(String text) { return text.startsWith("{\"app\":\"") && text.substring(0,Math.min(80,text.length())).contains("\"locked\":1"); }
    static String appOf(String locked) { return field(locked,"app"); }
    /** Throws if the password is another, or the file is damaged. */
    static String unlock(String password,String locked) throws GeneralSecurityException {
        try {
            int from=locked.indexOf("\"rounds\":")+9,rounds=Integer.parseInt(locked.substring(from,locked.indexOf(',',from)));
            if(rounds<1 || rounds>MOST_ROUNDS) throw new GeneralSecurityException("Not a locked file");
            return open(key(password,Base64.getDecoder().decode(field(locked,"salt")),rounds),field(locked,"app"),field(locked,"data"));
        } catch(IllegalArgumentException | IndexOutOfBoundsException damaged) { throw new GeneralSecurityException(damaged); }
    }
    private static String field(String text,String name) { int from=text.indexOf("\""+name+"\":\"")+name.length()+4; return text.substring(from,text.indexOf('"',from)); }

    private static SecretKey key(String password,byte[] salt,int rounds) throws GeneralSecurityException {
        PBEKeySpec spec=new PBEKeySpec(password.toCharArray(),salt,rounds,256);
        try { return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(),"AES"); }
        finally { spec.clearPassword(); }
    }
}
