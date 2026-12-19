package io.github.william730papa.earlylogin.core;

import io.github.william730papa.earlylogin.config.ServerProfile;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ServerMatcherTest {

    private static ServerProfile profile(boolean enabled, String host, String username, String tag) {
        return new ServerProfile(enabled, host, username, "/login $p", tag, List.of());
    }

    @Test
    void respectsFourTierPriorityOrder() {
        List<ServerProfile> servers = List.of(
            profile(true, "play.example.com", "", "host-any"),
            profile(true, "play.example.com", "Alice", "host-user"),
            profile(true, "play.example.com:25565", "", "hostport-any"),
            profile(true, "play.example.com:25565", "Alice", "hostport-user")
        );

        assertEquals("hostport-user", ServerMatcher.match(servers, "PLAY.EXAMPLE.COM:25565", "alice").orElseThrow().obfuscatedPassword());
        assertEquals("hostport-any", ServerMatcher.match(servers, "play.example.com:25565", "Bob").orElseThrow().obfuscatedPassword());
        assertEquals("host-user", ServerMatcher.match(servers, "play.example.com:25570", "ALICE").orElseThrow().obfuscatedPassword());
        assertEquals("host-any", ServerMatcher.match(servers, "play.example.com:25570", "Bob").orElseThrow().obfuscatedPassword());
    }

    @Test
    void treatsOmittedPortAs25565ForExactHostPortMatching() {
        List<ServerProfile> servers = List.of(
            profile(true, "play.example.com:25565", "", "default-port"),
            profile(true, "play.example.com:25570", "", "custom-port")
        );

        assertEquals("default-port", ServerMatcher.match(servers, "play.example.com", "Alice").orElseThrow().obfuscatedPassword());
        assertEquals("custom-port", ServerMatcher.match(servers, "play.example.com:25570", "Alice").orElseThrow().obfuscatedPassword());
    }

    @Test
    void skipsDisabledProfilesAndHandlesIpv6() {
        List<ServerProfile> servers = List.of(
            profile(false, "play.example.com:25565", "Alice", "disabled"),
            profile(true, "play.example.com", "", "enabled-fallback"),
            profile(true, "[::1]:25570", "", "ipv6")
        );

        assertEquals("enabled-fallback", ServerMatcher.match(servers, "play.example.com:25565", "Alice").orElseThrow().obfuscatedPassword());
        assertEquals("ipv6", ServerMatcher.match(servers, " [::1]:25570 ", "Alice").orElseThrow().obfuscatedPassword());
        assertEquals(Optional.empty(), ServerMatcher.match(servers, "other.example.com:25565", "Alice"));
    }

    @Test
    void normalizeHostHandlesWhitespaceTrailingDotsAndCase() {
        assertEquals("play.example.com:25565", ServerMatcher.normalizeHost("  PLAY.EXAMPLE.COM.:25565  "));
        assertEquals("play.example.com", ServerMatcher.normalizeHost("  Play.Example.Com. "));
        assertEquals("[::1]:25565", ServerMatcher.normalizeHost("[::1]:25565"));
        assertEquals("[::1]", ServerMatcher.normalizeHost("[::1]"));
        assertEquals("", ServerMatcher.normalizeHost(null));
    }
}
