package kr.campus.service;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.*;
import java.util.Base64;
public final class Passwords {
    private static final int ITERATIONS=210000;
    public static String hash(String password)throws Exception {
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
        return ITERATIONS+":"+Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(derive(password,salt,ITERATIONS));
    }
    public static boolean verify(String password,String encoded)throws Exception {
        var p=encoded.split(":");return MessageDigest.isEqual(Base64.getDecoder().decode(p[2]),derive(password,Base64.getDecoder().decode(p[1]),Integer.parseInt(p[0])));
    }
    private static byte[] derive(String password,byte[] salt,int iterations)throws Exception {return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(new PBEKeySpec(password.toCharArray(),salt,iterations,256)).getEncoded();}
}
