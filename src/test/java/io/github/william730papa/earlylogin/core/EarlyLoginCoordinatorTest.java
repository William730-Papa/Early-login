package io.github.william730papa.earlylogin.core;

import io.github.william730papa.earlylogin.config.ConfigStore;
import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.ServerProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class EarlyLoginCoordinatorTest {

    @TempDir
    Path tempDir;

    @Test
    void dispatchesOnceAndRespectsChannelToggles() {
        ConfigStore store = new ConfigStore(tempDir);
        store.init();
        String obf = store.codec().encode("s$ec\\ret");
        EarlyLoginConfig cfg = new EarlyLoginConfig(
            true, 1, 3000L, 180, false,
            false, true, true, true, true,
            EarlyLoginConfig.defaultRules(),
            EarlyLoginConfig.defaultExcludeRules(),
            List.of(new ServerProfile(true, "play.example.com:25565", "", "/login $p", obf, List.of()))
        );
        assertTrue(store.saveAndReload(cfg).success());

        ConnectionLoginState state = new ConnectionLoginState();
        long t0 = 5_000_000_000L;
        state.markPlayStarted(t0);
        EarlyLoginCoordinator coordinator = new EarlyLoginCoordinator(store, state);

        // SystemChat disabled, ActionBar enabled
        assertEquals(Optional.empty(), coordinator.evaluate(
            PromptChannel.SYSTEM_CHAT, "Use /login <password> to authenticate.",
            "play.example.com:25565", "Alice", t0 + 1_000L
        ));
        var decision = coordinator.evaluate(
            PromptChannel.ACTION_BAR, "Use /login <password> to authenticate.",
            "play.example.com:25565", "Alice", t0 + 2_000L
        );
        assertTrue(decision.isPresent());
        assertEquals("login s$ec\\ret", decision.get().command());
        assertFalse(decision.get().safeLogSummary().contains("s$ec\\ret"));

        // Second prompt on same connection blocked by maxSendsPerConnection=1
        assertEquals(Optional.empty(), coordinator.evaluate(
            PromptChannel.TITLE, "Use /login <password> to authenticate.",
            "play.example.com:25565", "Alice", t0 + TimeUnit.SECONDS.toNanos(10)
        ));
    }

    @Test
    void skipsWhenDisabledOrNoMatchingProfileOrBlankPassword() {
        ConfigStore store = new ConfigStore(tempDir);
        store.init();
        ConnectionLoginState state = new ConnectionLoginState();
        state.markPlayStarted(100L);
        EarlyLoginCoordinator coordinator = new EarlyLoginCoordinator(store, state);

        assertEquals(Optional.empty(), coordinator.evaluate(
            PromptChannel.SYSTEM_CHAT, "Use /login <password> to authenticate.",
            "unknown.example.com:25565", "Alice", 200L
        ));

        EarlyLoginConfig blankPass = new EarlyLoginConfig(
            true, 1, 3000L, 180, false,
            true, true, true, true, true,
            EarlyLoginConfig.defaultRules(),
            EarlyLoginConfig.defaultExcludeRules(),
            List.of(new ServerProfile(true, "play.example.com:25565", "", "/login $p", "", List.of()))
        );
        store.saveAndReload(blankPass);
        assertEquals(Optional.empty(), coordinator.evaluate(
            PromptChannel.SYSTEM_CHAT, "Use /login <password> to authenticate.",
            "play.example.com:25565", "Alice", 300L
        ));
    }

    @Test
    void testPromptHelperReturnsMaskedPreviewWithoutConsumingState() {
        EarlyLoginConfig cfg = EarlyLoginConfig.defaults();
        ServerProfile server = new ServerProfile(true, "play.example.com", "", "/l {password}", "obf1:secret", List.of());

        var hit = EarlyLoginCoordinator.testPrompt(cfg, server, "§eUse /login <password> to authenticate.");
        assertTrue(hit.matched());
        assertFalse(hit.excluded());
        assertEquals("/l ******", hit.maskedCommandPreview());

        var excluded = EarlyLoginCoordinator.testPrompt(cfg, server, "Login successful!");
        assertFalse(excluded.matched());
        assertTrue(excluded.excluded());
    }
}
