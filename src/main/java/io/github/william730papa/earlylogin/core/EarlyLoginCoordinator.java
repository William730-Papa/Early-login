package io.github.william730papa.earlylogin.core;

import io.github.william730papa.earlylogin.config.ConfigStore;
import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.ServerProfile;

import java.util.Optional;

/**
 * Pure-Java decision engine invoked on the Netty IO thread for each eligible inbound packet.
 */
public final class EarlyLoginCoordinator {

    private final ConfigStore store;
    private final ConnectionLoginState state;

    public EarlyLoginCoordinator(ConfigStore store, ConnectionLoginState state) {
        this.store = store;
        this.state = state;
    }

    public Optional<DispatchDecision> evaluate(
        PromptChannel channel,
        String rawText,
        String host,
        String username
    ) {
        return evaluate(channel, rawText, host, username, System.nanoTime());
    }

    public Optional<DispatchDecision> evaluate(
        PromptChannel channel,
        String rawText,
        String host,
        String username,
        long nowNanos
    ) {
        EarlyLoginConfig.CompiledSnapshot snapshot = store.snapshot();
        EarlyLoginConfig cfg = snapshot.config();
        if (!cfg.enabled() || !isChannelEnabled(cfg, channel)) {
            return Optional.empty();
        }
        Optional<ServerProfile> profileOpt = ServerMatcher.match(cfg.servers(), host, username);
        if (profileOpt.isEmpty()) {
            return Optional.empty();
        }
        ServerProfile profile = profileOpt.get();
        PromptDetector.MatchResult match = PromptDetector.detect(snapshot, profile, rawText);
        if (!match.matched()) {
            return Optional.empty();
        }
        String password = store.codec().decode(profile.obfuscatedPassword());
        Optional<String> commandOpt = CommandFormatter.format(profile.commandTemplate(), password);
        if (commandOpt.isEmpty()) {
            return Optional.empty();
        }
        if (!state.tryAcquire(cfg.maxSendsPerConnection(), cfg.cooldownMs(), cfg.listenWindowSeconds(), nowNanos)) {
            return Optional.empty();
        }
        String ruleLabel = match.rule() != null ? match.rule().displayLabel() : "rule";
        String safeSummary = "EarlyLogin sent command for server "
            + ServerMatcher.normalizeHost(host)
            + " (trigger: " + channel + ", matched rule: " + ruleLabel + ")";
        return Optional.of(new DispatchDecision(commandOpt.get(), safeSummary, cfg.logSafeStatus()));
    }

    public static TestOutcome testPrompt(EarlyLoginConfig config, ServerProfile profile, String rawText) {
        EarlyLoginConfig.CompiledSnapshot snapshot = EarlyLoginConfig.CompiledSnapshot.compile(config);
        PromptDetector.MatchResult result = PromptDetector.detect(snapshot, profile, rawText);
        String template = profile != null ? profile.commandTemplate() : ServerProfile.DEFAULT_COMMAND_TEMPLATE;
        String masked = CommandFormatter.formatMasked(template);
        String label = result.rule() != null ? result.rule().displayLabel() : "";
        return new TestOutcome(result.matched(), result.excluded(), label, masked);
    }

    private static boolean isChannelEnabled(EarlyLoginConfig cfg, PromptChannel channel) {
        return switch (channel) {
            case SYSTEM_CHAT -> cfg.checkSystemChat();
            case ACTION_BAR -> cfg.checkActionBar();
            case TITLE -> cfg.checkTitle();
            case SUBTITLE -> cfg.checkSubtitle();
        };
    }

    public record DispatchDecision(String command, String safeLogSummary, boolean logSafeStatus) {
    }

    public record TestOutcome(boolean matched, boolean excluded, String ruleLabel, String maskedCommandPreview) {
    }
}
