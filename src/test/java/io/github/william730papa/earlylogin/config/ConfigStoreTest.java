package io.github.william730papa.earlylogin.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ConfigStoreTest {

    @TempDir
    Path tempDir;

    @Test
    void initCreatesDefaultConfigWithSpecDefaults() {
        ConfigStore store = new ConfigStore(tempDir);
        store.init();

        assertTrue(Files.exists(tempDir.resolve("earlylogin.json")));
        EarlyLoginConfig cfg = store.get();
        assertTrue(cfg.enabled());
        assertEquals(1, cfg.maxSendsPerConnection());
        assertEquals(3000L, cfg.cooldownMs());
        assertEquals(180, cfg.listenWindowSeconds());
        assertFalse(cfg.rearmOnServerSwitch());
        assertTrue(cfg.checkSystemChat());
        assertTrue(cfg.checkActionBar());
        assertTrue(cfg.checkTitle());
        assertTrue(cfg.checkSubtitle());
        assertTrue(cfg.logSafeStatus());
        assertFalse(cfg.rules().isEmpty());
        assertFalse(cfg.excludeRules().isEmpty());
        assertTrue(cfg.servers().isEmpty());
    }

    @Test
    void saveAndReloadSwapsSnapshotAtomicallyAndPersists() {
        ConfigStore store = new ConfigStore(tempDir);
        store.init();

        String obf = store.codec().encode("demo-pass");
        ServerProfile server = new ServerProfile(
            true,
            "play.example.com:25565",
            "PlayerOne",
            "/login $p",
            obf,
            List.of()
        );
        EarlyLoginConfig updated = new EarlyLoginConfig(
            true,
            2,
            1500L,
            120,
            true,
            true,
            false,
            true,
            false,
            true,
            EarlyLoginConfig.defaultRules(),
            EarlyLoginConfig.defaultExcludeRules(),
            List.of(server)
        );

        ConfigStore.SaveResult result = store.saveAndReload(updated);
        assertTrue(result.success(), () -> "Expected success, got: " + result.errors());
        assertEquals(2, store.get().maxSendsPerConnection());
        assertEquals(120, store.get().listenWindowSeconds());
        assertEquals(1, store.get().servers().size());
        assertFalse(Files.exists(tempDir.resolve("earlylogin.json.tmp")));

        ConfigStore reloaded = new ConfigStore(tempDir);
        reloaded.init();
        assertEquals("play.example.com:25565", reloaded.get().servers().get(0).host());
        assertEquals("demo-pass", reloaded.codec().decode(reloaded.get().servers().get(0).obfuscatedPassword()));
    }

    @Test
    void saveRejectsInvalidRegexWithoutReplacingCurrentSnapshotOrFile() throws Exception {
        ConfigStore store = new ConfigStore(tempDir);
        store.init();
        String originalJson = Files.readString(tempDir.resolve("earlylogin.json"));

        EarlyLoginConfig bad = new EarlyLoginConfig(
            true,
            1,
            3000L,
            180,
            false,
            true,
            true,
            true,
            true,
            true,
            List.of(new MatchRule(true, MatchType.REGEX, "[unclosed", "Broken")),
            List.of(),
            List.of()
        );

        ConfigStore.SaveResult result = store.saveAndReload(bad);
        assertFalse(result.success());
        assertFalse(result.errors().isEmpty());
        assertEquals(originalJson, Files.readString(tempDir.resolve("earlylogin.json")));
        assertEquals(EarlyLoginConfig.defaultRules().size(), store.get().rules().size());
    }

    @Test
    void corruptJsonIsBackedUpAndDefaultsAreLoaded() throws Exception {
        Files.writeString(tempDir.resolve("earlylogin.json"), "{ not valid json !!!");

        ConfigStore store = new ConfigStore(tempDir);
        store.init();

        assertEquals(180, store.get().listenWindowSeconds());
        try (Stream<Path> files = Files.list(tempDir)) {
            boolean hasBackup = files.anyMatch(p -> p.getFileName().toString().startsWith("earlylogin.json.corrupt-"));
            assertTrue(hasBackup, "Expected corrupt config backup file");
        }
    }

    @Test
    void invalidNumericBoundsAreRejectedOnSave() {
        ConfigStore store = new ConfigStore(tempDir);
        store.init();

        EarlyLoginConfig outOfRange = new EarlyLoginConfig(
            true,
            9,
            -1L,
            -5,
            false,
            true,
            true,
            true,
            true,
            true,
            EarlyLoginConfig.defaultRules(),
            EarlyLoginConfig.defaultExcludeRules(),
            List.of()
        );

        ConfigStore.SaveResult result = store.saveAndReload(outOfRange);
        assertFalse(result.success());
        assertTrue(result.errors().size() >= 3);
    }
}
