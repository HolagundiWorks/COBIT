package local.dashboard;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Where and when a measurement was taken, signed with a key that never leaves the phone it was taken on. It covers the
 * figures but not the description, so a changed figure no longer fits it. The same class is in both apps, so change it in both.
 */
final class Seal {
    private static final Set<String> HOLDS=Collections.synchronizedSet(new HashSet<>());
    /** The project or bill it was taken for and the measurement in it, the place as latitude,longitude, how near in metres, and when. */
    final String of,place; final int near; final long at;
    private final String key,sign;

    private Seal(String of,String place,int near,long at,String key,String sign) { this.of=of; this.place=place; this.near=near; this.at=at; this.key=key; this.sign=sign; }

    private byte[] words(String item,String[] cells) { return (of+"\n"+item+"\n"+cells[1]+"\n"+cells[2]+"\n"+cells[3]+"\n"+cells[4]+"\n"+place+"\n"+near+"\n"+at).getBytes(StandardCharsets.UTF_8); }

    static Seal make(PrivateKey secret,PublicKey known,String of,String item,String[] cells,double latitude,double longitude,int near,long at) throws GeneralSecurityException {
        Seal plain=new Seal(of,String.format(Locale.ROOT,"%.6f,%.6f",latitude,longitude),near,at,Base64.getEncoder().encodeToString(known.getEncoded()),"");
        Signature signature=Signature.getInstance("SHA256withECDSA"); signature.initSign(secret); signature.update(plain.words(item,cells));
        return new Seal(plain.of,plain.place,near,at,plain.key,Base64.getEncoder().encodeToString(signature.sign()));
    }

    /** Whether these are the figures that were taken there. */
    boolean holds(String item,String[] cells) {
        String all=text()+"\n"+new String(words(item,cells),StandardCharsets.UTF_8); if(HOLDS.contains(all)) return true;
        try {
            Signature signature=Signature.getInstance("SHA256withECDSA"); signature.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(key))));
            signature.update(words(item,cells)); if(!signature.verify(Base64.getDecoder().decode(sign))) return false;
        } catch(GeneralSecurityException | IllegalArgumentException wrong) { return false; }
        if(HOLDS.size()>20000) HOLDS.clear(); HOLDS.add(all); return true;
    }

    String text() { return of+"|"+place+"|"+near+"|"+at+"|"+key+"|"+sign; }
    /** Null if there is none, or it is not one. */
    static Seal read(String text) {
        String[] part=text==null?new String[0]:text.split("\\|",-1);
        if(part.length!=6 || text.length()>1200 || !part[0].matches("[A-Za-z0-9_-]{1,80}/[A-Za-z0-9_-]{1,80}") || !part[1].matches("-?\\d{1,2}\\.\\d{6},-?\\d{1,3}\\.\\d{6}") || !part[2].matches("\\d{1,4}") || !part[3].matches("\\d{12,14}")) return null;
        return new Seal(part[0],part[1],Integer.parseInt(part[2]),Long.parseLong(part[3]),part[4],part[5]);
    }

    /** 15.26891, 76.38712 ±8 m · 24 Dec 2026, 10:42 am */
    String about() { return where()+" · "+when(); }
    String where() { String[] both=place.split(","); return String.format(Locale.ROOT,"%.5f, %.5f ±%d m",Double.parseDouble(both[0]),Double.parseDouble(both[1]),near).replace('-','−'); }
    String when() { return java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a",Locale.ENGLISH).format(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.of("Asia/Kolkata"))).replace("AM","am").replace("PM","pm"); }
}
