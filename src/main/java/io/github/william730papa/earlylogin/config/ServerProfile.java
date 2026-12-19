package io.github.william730papa.earlylogin.config;

import java.util.List;

public record ServerProfile(
    boolean enabled,
    String host,
    String username,
    String commandTemplate,
    String obfuscatedPassword,
    List<MatchRule> customRules
) {
    public static final String DEFAULT_COMMAND_TEMPLATE = "/login $p";

    public ServerProfile {
        host = host == null ? "" : host.trim();
        username = username == null ? "" : username.trim();
        commandTemplate = (commandTemplate == null || commandTemplate.isBlank())
            ? DEFAULT_COMMAND_TEMPLATE
            : commandTemplate.trim();
        obfuscatedPassword = obfuscatedPassword == null ? "" : obfuscatedPassword;
        customRules = customRules == null ? List.of() : List.copyOf(customRules);
    }
}
