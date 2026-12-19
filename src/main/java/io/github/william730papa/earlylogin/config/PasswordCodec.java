package io.github.william730papa.earlylogin.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Local basic obfuscation for stored passwords (obf1: + XOR with per-install key + Base64).
 * Explicitly NOT cryptographic security against a local attacker or malware.
 */
public final class PasswordCodec {

    public static final String PREFIX = "obf1:";
    private static final int KEY_BYTES = 32;
    private static final Logger LOGGER = LoggerFactory.getLogger("earlylogin");

    private final Path keyFile;
    private final SecureRandom random = new SecureRandom();
    private volatile byte[] cachedKey;

    public PasswordCodec(Path keyFile) {
        this.keyFile = keyFile;
    }

    public String encode(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return "";
        }
        try {
            byte[] key = getOrCreateKey();
            byte[] data = plaintext.getBytes(StandardCharsets.UTF_8);
            byte[] xored = xor(data, key);
            return PREFIX + Base64.getEncoder().encodeToString(xored);
        } catch (IOException e) {
            LOGGER.warn("EarlyLogin failed to persist obfuscation key file; password not saved");
            return "";
        }
    }

    public String decode(String obfuscated) {
        if (obfuscated == null || obfuscated.isEmpty()) {
            return "";
        }
        if (!obfuscated.startsWith(PREFIX)) {
            LOGGER.warn("EarlyLogin ignored password entry with unrecognized prefix");
            return "";
        }
        try {
            byte[] key = loadKeyIfPresent();
            if (key == null || key.length == 0) {
                LOGGER.warn("EarlyLogin obfuscation key file is missing or empty; cannot decode stored password");
                return "";
            }
            byte[] xored = Base64.getDecoder().decode(obfuscated.substring(PREFIX.length()));
            return new String(xor(xored, key), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException | IOException e) {
            LOGGER.warn("EarlyLogin failed to decode stored password entry");
            return "";
        }
    }

    private byte[] getOrCreateKey() throws IOException {
        byte[] existing = loadKeyIfPresent();
        if (existing != null && existing.length > 0) {
            return existing;
        }
        synchronized (this) {
            existing = loadKeyIfPresent();
            if (existing != null && existing.length > 0) {
                return existing;
            }
            byte[] key = new byte[KEY_BYTES];
            random.nextBytes(key);
            if (keyFile.getParent() != null) {
                Files.createDirectories(keyFile.getParent());
            }
            Files.writeString(keyFile, Base64.getEncoder().encodeToString(key), StandardCharsets.UTF_8);
            cachedKey = key;
            return key;
        }
    }

    private byte[] loadKeyIfPresent() throws IOException {
        byte[] local = cachedKey;
        if (local != null) {
            return local;
        }
        if (!Files.exists(keyFile)) {
            return null;
        }
        String raw = Files.readString(keyFile, StandardCharsets.UTF_8).trim();
        if (raw.isEmpty()) {
            return new byte[0];
        }
        try {
            byte[] decoded = Base64.getDecoder().decode(raw);
            cachedKey = decoded;
            return decoded;
        } catch (IllegalArgumentException e) {
            return new byte[0];
        }
    }

    private static byte[] xor(byte[] data, byte[] key) {
        byte[] out = new byte[data.length];
        for (int i = 0; i < data.length; i++) {
            out[i] = (byte) (data[i] ^ key[i % key.length]);
        }
        return out;
    }
}
