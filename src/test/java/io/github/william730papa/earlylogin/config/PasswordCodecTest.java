package io.github.william730papa.earlylogin.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PasswordCodecTest {

    @TempDir
    Path tempDir;

    @Test
    void roundTripsPlaintextAndCreatesKeyFile() {
        Path keyFile = tempDir.resolve("earlylogin.key");
        PasswordCodec codec = new PasswordCodec(keyFile);

        String secret = "p@ss$w0rd\\with spaces!中文";
        String encoded = codec.encode(secret);

        assertTrue(encoded.startsWith(PasswordCodec.PREFIX));
        assertFalse(encoded.contains("p@ss"));
        assertTrue(Files.exists(keyFile));
        assertEquals(secret, codec.decode(encoded));
    }

    @Test
    void reusesExistingKeyAcrossInstances() {
        Path keyFile = tempDir.resolve("earlylogin.key");
        PasswordCodec first = new PasswordCodec(keyFile);
        String encoded = first.encode("example-secret-123");

        PasswordCodec second = new PasswordCodec(keyFile);
        assertEquals("example-secret-123", second.decode(encoded));
    }

    @Test
    void emptyAndNullReturnEmptyStringWithoutCreatingKey() {
        Path keyFile = tempDir.resolve("earlylogin.key");
        PasswordCodec codec = new PasswordCodec(keyFile);

        assertEquals("", codec.encode(""));
        assertEquals("", codec.encode(null));
        assertEquals("", codec.decode(""));
        assertEquals("", codec.decode(null));
        assertFalse(Files.exists(keyFile));
    }

    @Test
    void corruptPayloadReturnsEmptyWithoutThrowing() {
        Path keyFile = tempDir.resolve("earlylogin.key");
        PasswordCodec codec = new PasswordCodec(keyFile);
        codec.encode("seed");

        assertEquals("", codec.decode("not-obfuscated"));
        assertEquals("", codec.decode("obf1:!!!invalid-base64!!!"));
        assertEquals("", codec.decode("obf9:AAAA"));
    }

    @Test
    void missingOrEmptyKeyReturnsEmptyOnDecode() throws Exception {
        Path keyFile = tempDir.resolve("missing.key");
        PasswordCodec codec = new PasswordCodec(keyFile);
        assertEquals("", codec.decode("obf1:AAAA"));

        Path emptyKey = tempDir.resolve("empty.key");
        Files.writeString(emptyKey, "   ");
        PasswordCodec emptyCodec = new PasswordCodec(emptyKey);
        assertEquals("", emptyCodec.decode("obf1:AAAA"));
    }
}
