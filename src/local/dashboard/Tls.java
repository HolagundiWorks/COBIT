package local.dashboard;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.ParcelFileDescriptor;
import android.system.ErrnoException;
import android.system.Os;
import android.system.OsConstants;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;

/**
 * HTTPS for the page the PC opens. The key and its certificate are made on this phone and stay in the Vault. No authority
 * vouches for an address inside a home or office, so the browser asks once; the fingerprint is how the user can tell.
 */
final class Tls {
    private static final long DAYS=825;
    private final SSLContext context;
    /** SHA-256 of the certificate, as browsers show it. */
    final String fingerprint;

    /** `address` is the phone's on the local network, or null. */
    Tls(Context app,String name,String address) throws IOException {
        try {
            SharedPreferences store=Vault.open(app,"tls"); KeyFactory keys=KeyFactory.getInstance("EC"); X509Certificate certificate=null; PrivateKey secret=null;
            if(store.contains("key")) try {
                secret=keys.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(store.getString("key","")))); certificate=read(Base64.getDecoder().decode(store.getString("certificate","")));
                if(certificate.getNotAfter().toInstant().isBefore(Instant.now().plus(Duration.ofDays(7))) || certificate.getNotBefore().toInstant().isAfter(Instant.now())
                    || address!=null && !Arrays.asList(store.getString("addresses","").split(" ")).contains(address)) certificate=null;
            } catch(GeneralSecurityException | IllegalArgumentException damaged) { certificate=null; }
            if(certificate==null) {
                // A key of its own each time, so that no old certificate is good for the new one.
                KeyPairGenerator maker=KeyPairGenerator.getInstance("EC"); maker.initialize(new ECGenParameterSpec("secp256r1")); KeyPair pair=maker.generateKeyPair();
                String places=address==null?"127.0.0.1":"127.0.0.1 "+address;
                byte[] made=SelfSigned.make(pair,name+" on this phone",Arrays.asList(places.split(" ")),new BigInteger(1,Crypt.random(16)).setBit(120),Instant.now().minus(Duration.ofDays(1)),Instant.now().plus(Duration.ofDays(DAYS-1)));
                certificate=read(made); certificate.verify(pair.getPublic()); secret=pair.getPrivate();
                store.edit().putString("key",Base64.getEncoder().encodeToString(secret.getEncoded())).putString("certificate",Base64.getEncoder().encodeToString(made)).putString("addresses",places).commit();
            }
            KeyStore holder=KeyStore.getInstance(KeyStore.getDefaultType()); holder.load(null,null); holder.setKeyEntry("page",secret,new char[0],new Certificate[]{certificate});
            KeyManagerFactory managers=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()); managers.init(holder,new char[0]);
            context=SSLContext.getInstance("TLS"); context.init(managers.getKeyManagers(),null,null);
            StringBuilder hex=new StringBuilder(); for(byte one:MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded())) hex.append(hex.length()==0?"":":").append(String.format(Locale.US,"%02X",one));
            fingerprint=hex.toString();
        } catch(GeneralSecurityException error) { throw new IOException(error); }
    }
    private static X509Certificate read(byte[] bytes) throws GeneralSecurityException { return (X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(bytes)); }

    /** The encrypted connection over this one. A browser that came without encryption is sent to the right address, and null returned. */
    Socket secure(Socket plain) throws IOException {
        byte[] first=new byte[1];
        try(ParcelFileDescriptor same=ParcelFileDescriptor.fromSocket(plain)) { if(Os.recvfrom(same.getFileDescriptor(),first,0,1,OsConstants.MSG_PEEK,null)<1) return null; }
        catch(ErrnoException silent) { return null; }
        if(first[0]!=0x16) { redirect(plain); return null; }
        SSLSocket secure=(SSLSocket)context.getSocketFactory().createSocket(plain,plain.getInetAddress().getHostAddress(),plain.getPort(),true);
        secure.setUseClientMode(false);
        java.util.List<String> kept=new java.util.ArrayList<>(); for(String one:secure.getSupportedProtocols()) if(one.equals("TLSv1.2") || one.equals("TLSv1.3")) kept.add(one);
        secure.setEnabledProtocols(kept.toArray(new String[0]));
        return secure;
    }

    private static void redirect(Socket plain) throws IOException {
        InputStream in=plain.getInputStream(); StringBuilder request=new StringBuilder();
        for(int c;request.length()<8192 && !(request.length()>3 && request.indexOf("\r\n\r\n",request.length()-4)>=0) && (c=in.read())>=0;) request.append((char)c);
        String host=""; for(String line:request.toString().split("\r\n")) if(line.toLowerCase(Locale.ROOT).startsWith("host:")) host=line.substring(5).trim();
        String answer=host.matches("(\\d{1,3}(\\.\\d{1,3}){3}|localhost)(:\\d+)?")?"307 Temporary Redirect\r\nLocation: https://"+host+"/\r\n":"400 Bad Request\r\n";
        plain.getOutputStream().write(("HTTP/1.1 "+answer+"Content-Length: 0\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n").getBytes(StandardCharsets.US_ASCII)); plain.getOutputStream().flush();
    }
}
