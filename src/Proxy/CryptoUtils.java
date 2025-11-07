package Proxy;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.security.MessageDigest;
import java.util.Arrays;

/**
 * CryptoUtils - funções simples para derivar uma chave a partir de uma senha e
 * encriptar/decriptar bytes com AES/ECB/PKCS5Padding (para simplicidade).
 *
 * Observação: para produção, use modos de operação mais seguros (CBC/GCM) e IV.
 */
public class CryptoUtils {

    public static SecretKey deriveKeyFromPassword(String password) {
        try {
            // Deriva um key de 16 bytes (AES-128) usando SHA-256 e truncando
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] key = sha.digest(password.getBytes("UTF-8"));
            byte[] key16 = Arrays.copyOf(key, 16);
            return new SecretKeySpec(key16, "AES");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] encrypt(byte[] data, SecretKey key) {
        try {
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            return cipher.doFinal(data);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public static byte[] decrypt(byte[] data, SecretKey key) {
        try {
            Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
            cipher.init(Cipher.DECRYPT_MODE, key);
            return cipher.doFinal(data);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
