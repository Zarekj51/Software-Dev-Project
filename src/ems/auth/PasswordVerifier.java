/* Verifies passwords against their stored PBKDF2 values. */
package ems.auth;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordVerifier {
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 600_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;

    private PasswordVerifier() {
    }

    public static String hash(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        Base64.Encoder encoder = Base64.getEncoder();
        return ALGORITHM + "$" + ITERATIONS + "$" + encoder.encodeToString(salt)
                + "$" + encoder.encodeToString(derive(password, salt));
    }

    public static boolean matches(char[] password, String storedValue) {
        if (password == null || password.length == 0 || storedValue == null) {
            return false;
        }

        String[] parts = storedValue.split("\\$", -1);
        if (parts.length != 4 || !ALGORITHM.equals(parts[0])
                || !Integer.toString(ITERATIONS).equals(parts[1])) {
            return false;
        }

        Base64.Decoder decoder = Base64.getDecoder();
        byte[] salt;
        byte[] expectedHash;
        try {
            salt = decoder.decode(parts[2]);
            expectedHash = decoder.decode(parts[3]);
        } catch (IllegalArgumentException error) {
            return false;
        }
        if (salt.length != SALT_BYTES || expectedHash.length != HASH_BITS / Byte.SIZE) {
            return false;
        }

        return MessageDigest.isEqual(derive(password, salt), expectedHash);
    }

    private static byte[] derive(char[] password, byte[] salt) {
        PBEKeySpec key = new PBEKeySpec(password, salt, ITERATIONS, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(key).getEncoded();
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("Password verification is unavailable.", error);
        } finally {
            key.clearPassword();
        }
    }
}
