package io.github.william730papa.earlylogin.config;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public record MatchRule(boolean enabled, MatchType type, String pattern, String label) {

    public static final int REGEX_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    public MatchRule {
        type = type == null ? MatchType.KEYWORD : type;
        pattern = pattern == null ? "" : pattern;
        label = label == null ? "" : label;
    }

    public String displayLabel() {
        return label.isBlank() ? pattern : label;
    }

    /**
     * Returns {@code null} when valid, or a short human-readable error message otherwise.
     */
    public String validate() {
        if (!enabled) {
            return null;
        }
        if (pattern.isBlank()) {
            return "Rule pattern cannot be blank (" + displayLabel() + ")";
        }
        if (type == MatchType.REGEX) {
            try {
                Pattern.compile(pattern, REGEX_FLAGS);
            } catch (PatternSyntaxException e) {
                return "Invalid regex in rule '" + displayLabel() + "': " + e.getDescription();
            }
        }
        return null;
    }

    /**
     * Compiles this rule for regex matching, or returns {@code null} for keyword rules.
     * Throws {@link PatternSyntaxException} when a regex rule is invalid.
     */
    public Pattern compile() {
        if (type != MatchType.REGEX || pattern.isBlank()) {
            return null;
        }
        return Pattern.compile(pattern, REGEX_FLAGS);
    }
}
