package local.dashboard;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.Signature;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Makes a certificate for a web server that is signed by its own key (X.509 version 3, ECDSA with SHA-256), as Android has nothing public for it. */
final class SelfSigned {
    private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("yyyyMMddHHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final byte[] NAME={0x55,4,3}, ALTERNATIVES={0x55,0x1d,0x11}, LIMITS={0x55,0x1d,0x13}, USE={0x55,0x1d,0x25};
    private static final byte[] SERVER={0x2b,6,1,5,5,7,3,1}, ECDSA_SHA256={0x2a,(byte)0x86,0x48,(byte)0xce,0x3d,4,3,2};

    private SelfSigned() { }

    /** The key pair is on the curve P-256; the addresses are those of IP version 4 that the server answers at. */
    static byte[] make(KeyPair pair,String name,List<String> addresses,BigInteger serial,Instant from,Instant to) throws GeneralSecurityException {
        ByteArrayOutputStream places=new ByteArrayOutputStream(); add(places,part(0x82,"localhost".getBytes(StandardCharsets.US_ASCII)));
        for(String address:addresses) { String[] four=address.split("\\."); byte[] bytes=new byte[4]; for(int i=0;i<4;i++) bytes[i]=(byte)Integer.parseInt(four[i]); add(places,part(0x87,bytes)); }
        byte[] method=part(0x30,part(6,ECDSA_SHA256)),who=part(0x30,part(0x31,part(0x30,part(6,NAME),part(0x0c,name.getBytes(StandardCharsets.UTF_8)))));
        byte[] body=part(0x30,part(0xa0,part(2,new byte[]{2})),part(2,serial.toByteArray()),method,who,
            part(0x30,time(from),time(to)),who,pair.getPublic().getEncoded(),
            part(0xa3,part(0x30,extra(LIMITS,true,part(0x30)),extra(USE,false,part(0x30,part(6,SERVER))),extra(ALTERNATIVES,false,part(0x30,places.toByteArray())))));
        Signature signature=Signature.getInstance("SHA256withECDSA"); signature.initSign(pair.getPrivate()); signature.update(body);
        return part(0x30,body,method,part(3,new byte[]{0},signature.sign()));
    }

    private static byte[] time(Instant when) {
        String text=TIME.format(when);
        // Until 2049 a certificate must give the year in two digits.
        return Integer.parseInt(text.substring(0,4))<2050?part(0x17,text.substring(2).getBytes(StandardCharsets.US_ASCII)):part(0x18,text.getBytes(StandardCharsets.US_ASCII));
    }
    private static byte[] extra(byte[] what,boolean critical,byte[] value) { return critical?part(0x30,part(6,what),part(1,new byte[]{(byte)0xff}),part(4,value)):part(0x30,part(6,what),part(4,value)); }

    /** One DER element of these contents. */
    private static byte[] part(int tag,byte[]... contents) {
        ByteArrayOutputStream inside=new ByteArrayOutputStream(),out=new ByteArrayOutputStream(); for(byte[] one:contents) add(inside,one);
        int length=inside.size(); out.write(tag);
        if(length<128) out.write(length); else if(length<256) { out.write(0x81); out.write(length); } else { out.write(0x82); out.write(length>>8); out.write(length); }
        add(out,inside.toByteArray()); return out.toByteArray();
    }
    private static void add(ByteArrayOutputStream out,byte[] bytes) { out.write(bytes,0,bytes.length); }
}
