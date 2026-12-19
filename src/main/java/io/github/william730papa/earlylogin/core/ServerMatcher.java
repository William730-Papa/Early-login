package io.github.william730papa.earlylogin.core;

import io.github.william730papa.earlylogin.config.ServerProfile;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ServerMatcher {

    public static final String DEFAULT_PORT = "25565";

    private ServerMatcher() {
    }

    /**
     * Normalizes a server address to lowercase, trimmed, without trailing DNS dots before the port.
     */
    public static String normalizeHost(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            return "";
        }
        HostPort hp = splitHostPort(trimmed);
        String host = stripTrailingDots(hp.host());
        if (hp.port() != null && !hp.port().isEmpty()) {
            return host + ":" + hp.port();
        }
        return host;
    }

    /**
     * Matches the most specific enabled profile:
     * 1. exact host:port + exact username
     * 2. exact host:port + any username
     * 3. host (no port) + exact username
     * 4. host (no port) + any username
     */
    public static Optional<ServerProfile> match(List<ServerProfile> profiles, String rawHost, String rawUsername) {
        if (profiles == null || profiles.isEmpty()) {
            return Optional.empty();
        }
        String normIncoming = normalizeHost(rawHost);
        if (normIncoming.isEmpty()) {
            return Optional.empty();
        }
        HostPort incoming = splitHostPort(normIncoming);
        String incomingHost = incoming.host();
        String incomingHostPort = incomingHost + ":" + (incoming.port() != null ? incoming.port() : DEFAULT_PORT);
        String normUser = rawUsername == null ? "" : rawUsername.trim().toLowerCase(Locale.ROOT);

        ServerProfile tier2 = null;
        ServerProfile tier3 = null;
        ServerProfile tier4 = null;

        for (ServerProfile profile : profiles) {
            if (profile == null || !profile.enabled()) {
                continue;
            }
            String normProfileHost = normalizeHost(profile.host());
            if (normProfileHost.isEmpty()) {
                continue;
            }
            HostPort pp = splitHostPort(normProfileHost);
            boolean hasExplicitPort = pp.port() != null && !pp.port().isEmpty();
            String profileHost = pp.host();
            String profileHostPort = profileHost + ":" + (hasExplicitPort ? pp.port() : DEFAULT_PORT);
            String profileUser = profile.username().toLowerCase(Locale.ROOT);

            boolean exactUser = !profileUser.isEmpty() && profileUser.equals(normUser);
            boolean anyUser = profileUser.isEmpty();

            if (hasExplicitPort && profileHostPort.equals(incomingHostPort)) {
                if (exactUser) {
                    return Optional.of(profile);
                }
                if (anyUser && tier2 == null) {
                    tier2 = profile;
                }
            } else if (!hasExplicitPort && profileHost.equals(incomingHost)) {
                if (exactUser && tier3 == null) {
                    tier3 = profile;
                } else if (anyUser && tier4 == null) {
                    tier4 = profile;
                }
            }
        }

        if (tier2 != null) {
            return Optional.of(tier2);
        }
        if (tier3 != null) {
            return Optional.of(tier3);
        }
        return Optional.ofNullable(tier4);
    }

    private static String stripTrailingDots(String host) {
        int end = host.length();
        while (end > 0 && host.charAt(end - 1) == '.') {
            end--;
        }
        return end == host.length() ? host : host.substring(0, end);
    }

    private static HostPort splitHostPort(String normalized) {
        if (normalized.startsWith("[")) {
            int close = normalized.indexOf(']');
            if (close > 0) {
                String host = normalized.substring(0, close + 1);
                if (close + 1 < normalized.length() && normalized.charAt(close + 1) == ':') {
                    return new HostPort(host, normalized.substring(close + 2));
                }
                return new HostPort(host, null);
            }
            return new HostPort(normalized, null);
        }
        int firstColon = normalized.indexOf(':');
        int lastColon = normalized.lastIndexOf(':');
        if (firstColon >= 0 && firstColon == lastColon) {
            String host = normalized.substring(0, firstColon);
            String port = normalized.substring(firstColon + 1);
            return new HostPort(host, port.isEmpty() ? null : port);
        }
        return new HostPort(normalized, null);
    }

    private record HostPort(String host, String port) {
    }
}
