import com.android.apksig.ApkSigner;
import com.android.apksig.ApkVerifier;
import java.nio.file.*;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;

public class SignQuiz {
  private static final String PIN = "528cd04cca4fc396a32aeae4c7d57aa2aa78cea270018501343bb6ccc57abc4d";
  static void check(X509Certificate cert) throws Exception {
    String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cert.getEncoded()));
    if(!PIN.equals(hash)) throw new SecurityException("Signing certificate mismatch");
  }
  public static void main(String[] args) throws Exception {
    if(args.length!=2 && args.length!=3) throw new IllegalArgumentException("unsigned.apk output.apk [keystore.p12] or --verify signed.apk");
    Path output=Path.of(args[1]);
    if(args.length==3) {
      if(Files.exists(output)) throw new FileAlreadyExistsException(args[1]);
      char[] password=System.console()!=null ? System.console().readPassword("Signing password: ") :
          new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine().toCharArray();
      KeyStore ks=KeyStore.getInstance("PKCS12");
      try(var in=Files.newInputStream(Path.of(args[2]))){ks.load(in,password);}
      X509Certificate cert=(X509Certificate)ks.getCertificate("quiz");
      check(cert);
      var key=(PrivateKey)ks.getKey("quiz",password);
      Arrays.fill(password,'\0');
      var signer=new ApkSigner.SignerConfig.Builder("quiz",key,List.of(cert)).build();
      new ApkSigner.Builder(List.of(signer)).setInputApk(Path.of(args[0]).toFile())
        .setOutputApk(output.toFile()).setV1SigningEnabled(false).setV2SigningEnabled(true)
        .setV3SigningEnabled(true).setV4SigningEnabled(false).build().sign();
    }
    var result=new ApkVerifier.Builder(output.toFile()).setMinCheckedPlatformVersion(26).build().verify();
    if(!result.isVerified() || !result.isVerifiedUsingV2Scheme() || result.getSignerCertificates().size()!=1)
      throw new SecurityException(result.getErrors().toString());
    check(result.getSignerCertificates().get(0));
    System.out.println("OK v2="+result.isVerifiedUsingV2Scheme()+" v3="+result.isVerifiedUsingV3Scheme()+" certificate="+PIN);
  }
}
