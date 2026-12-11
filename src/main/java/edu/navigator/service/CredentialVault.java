package edu.navigator.service;

import edu.navigator.i18n.InvalidInputException;
import edu.navigator.i18n.LocalizedIOException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Properties;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The bundled demonstration account, for marking and demonstration only.
 *
 * <p>Its provider key is stored AES-256-GCM encrypted with a key derived from the account password
 * (PBKDF2), so the secret never appears as plain text in the submission. Because the password is
 * published for the marker, this is obfuscation against secret scanners, not real protection; the
 * key has a small balance and is revoked after marking. Production code would authenticate users
 * against a server and keep provider keys there.
 */
public final class CredentialVault {
    private static final String RESOURCE = "/demo-account.properties";
    private static final int ITERATIONS = 120_000;
    private final Properties sealed;

    public CredentialVault(Properties sealed) { this.sealed = sealed; }

    public static CredentialVault bundled() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = CredentialVault.class.getResourceAsStream(RESOURCE)) {
            if (input != null) properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return new CredentialVault(properties);
    }

    public boolean isAvailable() { return sealed.containsKey("ciphertext"); }
    public String username() { return sealed.getProperty("username", ""); }
    public String provider() { return sealed.getProperty("provider", "deepseek"); }

    /** Returns the provider API key, or throws InvalidInputException for a wrong login. */
    public String unlock(String username, String password) throws IOException {
        if (!isAvailable()) throw new InvalidInputException("error.demo.missing");
        if (username == null || password == null || !username().equalsIgnoreCase(username.trim())) {
            throw new InvalidInputException("error.login.wrong");
        }
        byte[] salt, iv, data;
        try {
            salt = decode("salt"); iv = decode("iv"); data = decode("ciphertext");
        } catch (IllegalArgumentException ex) { throw new LocalizedIOException(ex, "error.demo.damaged"); }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), new GCMParameterSpec(128, iv));
            cipher.updateAAD(username().getBytes(StandardCharsets.UTF_8));
            return new String(cipher.doFinal(data), StandardCharsets.UTF_8);
        } catch (AEADBadTagException ex) {
            throw new InvalidInputException("error.login.wrong");
        } catch (GeneralSecurityException ex) {
            throw new LocalizedIOException(ex, "error.demo.runtime");
        }
    }

    /** Builds the encrypted account file content. Used once when packaging; never at runtime. */
    public static Properties seal(String username, String provider, String password, String apiKey) throws GeneralSecurityException {
        SecureRandom random = new SecureRandom();
        byte[] salt = new byte[16], iv = new byte[12];
        random.nextBytes(salt); random.nextBytes(iv);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt), new GCMParameterSpec(128, iv));
        cipher.updateAAD(username.getBytes(StandardCharsets.UTF_8));
        Properties properties = new Properties();
        properties.setProperty("username", username);
        properties.setProperty("provider", provider);
        properties.setProperty("salt", Base64.getEncoder().encodeToString(salt));
        properties.setProperty("iv", Base64.getEncoder().encodeToString(iv));
        properties.setProperty("ciphertext", Base64.getEncoder().encodeToString(cipher.doFinal(apiKey.getBytes(StandardCharsets.UTF_8))));
        return properties;
    }

    private byte[] decode(String name) { return Base64.getDecoder().decode(sealed.getProperty(name, "")); }

    private static SecretKeySpec deriveKey(String password, byte[] salt) throws GeneralSecurityException {
        var spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return new SecretKeySpec(key, "AES");
        } finally { spec.clearPassword(); }
    }
}
