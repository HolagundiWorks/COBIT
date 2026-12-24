package local.dashboard;

import java.io.ByteArrayInputStream;
import java.math.BigInteger;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.*;
import java.security.spec.ECGenParameterSpec;
import java.time.*;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.*;

public final class CryptTest {
    static int wrong;
    static void yes(String what,boolean so) { if(!so) { wrong++; System.out.println("WRONG "+what); } }
    interface Work { Object run() throws Exception; }
    static void no(String what,Work work) { try { work.run(); yes(what,false); } catch(GeneralSecurityException right) { } catch(Exception other) { yes(what+" "+other,false); } }
    public static void main(String[] none) throws Exception {
        SecretKeySpec key=new SecretKeySpec(Crypt.random(32),"AES"),other=new SecretKeySpec(Crypt.random(32),"AES"); String text="Wall 4.50 × 3.00 − ₹1,200 ಕನ್ನಡ";
        String sealed=Crypt.seal(key,"notes/1",text); yes("opens",Crypt.open(key,"notes/1",sealed).equals(text)); yes("never the same twice",!sealed.equals(Crypt.seal(key,"notes/1",text))); yes("empty",Crypt.open(key,"a",Crypt.seal(key,"a","")).isEmpty());
        no("other key",()->Crypt.open(other,"notes/1",sealed)); no("moved to another entry",()->Crypt.open(key,"notes/2",sealed)); no("not base64",()->Crypt.open(key,"notes/1","***")); no("too short",()->Crypt.open(key,"notes/1","AAAA"));
        byte[] bytes=Base64.getDecoder().decode(sealed); for(int i=0;i<bytes.length;i++) { byte[] changed=bytes.clone(); changed[i]^=1; no("changed at "+i,()->Crypt.open(key,"notes/1",changed)); }
        String plain="{\"app\":\"ARLU\",\"notes\":\""+text+"\"}",locked=Crypt.lock("ARLU","correct horse",plain);
        yes("locked is told",Crypt.locked(locked) && !Crypt.locked(plain) && !Crypt.locked("") && Crypt.appOf(locked).equals("ARLU")); yes("nothing to read",!locked.contains("notes")); yes("unlocks",Crypt.unlock("correct horse",locked).equals(plain));
        no("wrong password",()->Crypt.unlock("correct hors",locked)); no("another app's",()->Crypt.unlock("correct horse",locked.replace("ARLU","ARTO"))); no("cut short",()->Crypt.unlock("correct horse",locked.substring(0,60))); no("too many rounds",()->Crypt.unlock("correct horse",locked.replace("200000","2000000000")));

        KeyPairGenerator maker=KeyPairGenerator.getInstance("EC"); maker.initialize(new ECGenParameterSpec("secp256r1")); KeyPair pair=maker.generateKeyPair(); Instant now=Instant.now();
        byte[] made=SelfSigned.make(pair,"ARTO on this phone",Arrays.asList("127.0.0.1","192.168.1.200"),new BigInteger(1,Crypt.random(16)).setBit(120),now.minus(Duration.ofDays(1)),now.plus(Duration.ofDays(824)));
        X509Certificate certificate=(X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(made)); certificate.verify(pair.getPublic()); certificate.checkValidity();
        yes("name",certificate.getSubjectX500Principal().getName().equals("CN=ARTO on this phone")); yes("version",certificate.getVersion()==3); yes("no authority",certificate.getBasicConstraints()==-1); yes("server",certificate.getExtendedKeyUsage().equals(Arrays.asList("1.3.6.1.5.5.7.3.1")));
        yes("addresses "+certificate.getSubjectAlternativeNames(),certificate.getSubjectAlternativeNames().toString().contains("192.168.1.200") && certificate.getSubjectAlternativeNames().toString().contains("127.0.0.1"));
        long days=Duration.between(certificate.getNotBefore().toInstant(),certificate.getNotAfter().toInstant()).toDays(); yes("days "+days,days==825); byte[] far=SelfSigned.make(pair,"X",Arrays.asList("10.0.0.1"),BigInteger.TEN,Instant.parse("2049-01-01T00:00:00Z"),Instant.parse("2051-01-01T00:00:00Z"));
        yes("past 2049",((X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(far))).getNotAfter().toInstant().equals(Instant.parse("2051-01-01T00:00:00Z")));

        // A browser that trusts it gets through, at an address it names and at no other.
        KeyStore mine=KeyStore.getInstance("PKCS12"); mine.load(null,null); mine.setKeyEntry("page",pair.getPrivate(),new char[0],new java.security.cert.Certificate[]{certificate}); KeyManagerFactory keys=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()); keys.init(mine,new char[0]); SSLContext server=SSLContext.getInstance("TLS"); server.init(keys.getKeyManagers(),null,null);
        KeyStore trusted=KeyStore.getInstance("PKCS12"); trusted.load(null,null); trusted.setCertificateEntry("page",certificate); TrustManagerFactory trust=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()); trust.init(trusted); SSLContext client=SSLContext.getInstance("TLS"); client.init(null,trust.getTrustManagers(),null);
        for(String host:new String[]{"192.168.1.200","192.168.1.201"}) {
            SSLServerSocket listening=(SSLServerSocket)server.getServerSocketFactory().createServerSocket(0,1,java.net.InetAddress.getLoopbackAddress()); Thread serving=new Thread(()->{ try(Socket one=listening.accept()) { one.getOutputStream().write("hello".getBytes()); } catch(java.io.IOException refused) { } }); serving.start(); boolean through;
            try(SSLSocket socket=(SSLSocket)client.getSocketFactory().createSocket(new Socket(java.net.InetAddress.getLoopbackAddress(),listening.getLocalPort()),host,443,true)) { SSLParameters strict=socket.getSSLParameters(); strict.setEndpointIdentificationAlgorithm("HTTPS"); socket.setSSLParameters(strict); byte[] five=new byte[5]; through=socket.getInputStream().read(five)==5 && new String(five).equals("hello"); } catch(java.io.IOException refused) { through=false; }
            yes("connection to "+host,through==host.endsWith("200")); serving.join(); listening.close();
        }
        System.out.println(wrong==0?"CryptTest: all right":"CryptTest: "+wrong+" WRONG"); if(wrong>0) System.exit(1);
    }
}
