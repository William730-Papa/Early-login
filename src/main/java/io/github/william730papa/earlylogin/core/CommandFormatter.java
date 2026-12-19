package io.github.william730papa.earlylogin.core;

import java.util.Optional;

public final class CommandFormatter {

    public static final String PLACEHOLDER_SHORT = "$p";
    public static final String PLACEHOLDER_LONG = "{password}";
    public static final String MASK = "******";

    private CommandFormatter() {
    }

    /**
     * Builds the command string passed to {@code ServerboundChatCommandPacket} (no leading slash).
     * Performs single-pass literal substitution so passwords containing {@code $}, {@code \},
     * or {@code {password}} are never treated as regex references or double-expanded.
     */
    public static Optional<String> format(String template, String password) {
        if (template == null || password == null || password.isEmpty()) {
            return Optional.empty();
        }
        if (containsControlChar(password) || containsControlChar(template)) {
            return Optional.empty();
        }
        String trimmed = template.trim();
        if (trimmed.isEmpty()) {
            return Optional.empty();
        }
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isBlank()) {
            return Optional.empty();
        }
        if (!trimmed.contains(PLACEHOLDER_SHORT) && !trimmed.contains(PLACEHOLDER_LONG)) {
            return Optional.empty();
        }
        String resolved = replacePlaceholdersSinglePass(trimmed, password);
        if (resolved.isBlank() || containsControlChar(resolved)) {
            return Optional.empty();
        }
        return Optional.of(resolved);
    }

    /**
     * Renders a masked preview suitable for GUI display (with leading slash).
     */
    public static String formatMasked(String template) {
        if (template == null || template.isBlank()) {
            return "/login " + MASK;
        }
        String trimmed = template.trim();
        if (!trimmed.startsWith("/")) {
            trimmed = "/" + trimmed;
        }
        return replacePlaceholdersSinglePass(trimmed, MASK);
    }

    private static String replacePlaceholdersSinglePass(String input, String replacement) {
        StringBuilder sb = new StringBuilder(input.length() + replacement.length());
        int i = 0;
        int len = input.length();
        while (i < len) {
            if (input.startsWith(PLACEHOLDER_SHORT, i)) {
                sb.append(replacement);
                i += PLACEHOLDER_SHORT.length();
            } else if (input.startsWith(PLACEHOLDER_LONG, i)) {
                sb.append(replacement);
                i += PLACEHOLDER_LONG.length();
            } else {
                sb.append(input.charAt(i));
                i++;
            }
        }
        return sb.toString();
    }

    private static boolean containsControlChar(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\r' || c == '\n' || c == '\0') {
                return true;
            }
        }
        return false;
    }
}
