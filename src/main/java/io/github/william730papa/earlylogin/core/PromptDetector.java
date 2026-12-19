package io.github.william730papa.earlylogin.core;

import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.ServerProfile;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class PromptDetector {

    private static final Pattern FORMATTING_CODES = Pattern.compile("(?i)§[0-9A-FK-ORX]");

    private PromptDetector() {
    }

    public static String stripFormatting(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        return FORMATTING_CODES.matcher(raw).replaceAll("").trim();
    }

    public static MatchResult detect(
        EarlyLoginConfig.CompiledSnapshot snapshot,
        ServerProfile serverProfile,
        String rawText
    ) {
        if (snapshot == null) {
            return MatchResult.miss();
        }
        String clean = stripFormatting(rawText);
        if (clean.isEmpty()) {
            return MatchResult.miss();
        }
        String lower = clean.toLowerCase(Locale.ROOT);

        for (EarlyLoginConfig.CompiledRule excluded : snapshot.excludeRules()) {
            if (excluded.matches(clean, lower)) {
                return MatchResult.excludedBy(excluded.rule());
            }
        }

        List<EarlyLoginConfig.CompiledRule> activeRules = snapshot.globalRules();
        if (serverProfile != null) {
            List<EarlyLoginConfig.CompiledRule> custom = snapshot.serverCustomRules().get(serverProfile);
            if (custom != null && !custom.isEmpty()) {
                activeRules = custom;
            }
        }

        for (EarlyLoginConfig.CompiledRule positive : activeRules) {
            if (positive.matches(clean, lower)) {
                return MatchResult.hit(positive.rule());
            }
        }
        return MatchResult.miss();
    }

    public record MatchResult(boolean matched, boolean excluded, MatchRule rule) {
        public static MatchResult miss() {
            return new MatchResult(false, false, null);
        }

        public static MatchResult hit(MatchRule rule) {
            return new MatchResult(true, false, rule);
        }

        public static MatchResult excludedBy(MatchRule rule) {
            return new MatchResult(false, true, rule);
        }
    }
}
