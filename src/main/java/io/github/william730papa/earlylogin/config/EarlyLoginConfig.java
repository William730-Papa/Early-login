package io.github.william730papa.earlylogin.config;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public record EarlyLoginConfig(
    boolean enabled,
    int maxSendsPerConnection,
    long cooldownMs,
    int listenWindowSeconds,
    boolean rearmOnServerSwitch,
    boolean checkSystemChat,
    boolean checkActionBar,
    boolean checkTitle,
    boolean checkSubtitle,
    boolean logSafeStatus,
    List<MatchRule> rules,
    List<MatchRule> excludeRules,
    List<ServerProfile> servers
) {
    public static final int DEFAULT_MAX_SENDS = 1;
    public static final int MIN_MAX_SENDS = 1;
    public static final int MAX_MAX_SENDS = 5;
    public static final long DEFAULT_COOLDOWN_MS = 3000L;
    public static final int DEFAULT_LISTEN_WINDOW_SECONDS = 180;

    public EarlyLoginConfig {
        rules = rules == null ? List.of() : List.copyOf(rules);
        excludeRules = excludeRules == null ? List.of() : List.copyOf(excludeRules);
        servers = servers == null ? List.of() : List.copyOf(servers);
    }

    public static EarlyLoginConfig defaults() {
        return new EarlyLoginConfig(
            true,
            DEFAULT_MAX_SENDS,
            DEFAULT_COOLDOWN_MS,
            DEFAULT_LISTEN_WINDOW_SECONDS,
            false,
            true,
            true,
            true,
            true,
            true,
            defaultRules(),
            defaultExcludeRules(),
            List.of()
        );
    }

    public static List<MatchRule> defaultRules() {
        return List.of(
            new MatchRule(true, MatchType.KEYWORD, "use /login", "Use /login"),
            new MatchRule(true, MatchType.KEYWORD, "/login <password>", "/login <password>"),
            new MatchRule(true, MatchType.KEYWORD, "/login <密码>", "/login <密码>"),
            new MatchRule(
                true,
                MatchType.REGEX,
                "(?:请|使用|输入|type|use|run)\\s*/(?:login|l)\\b",
                "Login command prompt"
            ),
            new MatchRule(
                true,
                MatchType.REGEX,
                "please\\s+(?:login|log\\s+in|authenticate)|请先?登录|尚未登录|您尚未登录",
                "Please login prompt"
            )
        );
    }

    public static List<MatchRule> defaultExcludeRules() {
        return List.of(
            new MatchRule(true, MatchType.KEYWORD, "logged in", "Already logged in"),
            new MatchRule(true, MatchType.KEYWORD, "login successful", "Login successful"),
            new MatchRule(true, MatchType.KEYWORD, "already authenticated", "Already authenticated"),
            new MatchRule(true, MatchType.KEYWORD, "authenticated successfully", "Authenticated successfully"),
            new MatchRule(true, MatchType.KEYWORD, "authentication failed", "Authentication failed"),
            new MatchRule(true, MatchType.KEYWORD, "wrong password", "Wrong password"),
            new MatchRule(true, MatchType.KEYWORD, "登录成功", "登录成功"),
            new MatchRule(true, MatchType.KEYWORD, "已登录", "已登录"),
            new MatchRule(true, MatchType.KEYWORD, "密码错误", "密码错误"),
            new MatchRule(true, MatchType.KEYWORD, "auto-login", "Auto-login self prefix"),
            new MatchRule(true, MatchType.KEYWORD, "[earlylogin]", "EarlyLogin self prefix")
        );
    }

    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (maxSendsPerConnection < MIN_MAX_SENDS || maxSendsPerConnection > MAX_MAX_SENDS) {
            errors.add("maxSendsPerConnection must be between " + MIN_MAX_SENDS + " and " + MAX_MAX_SENDS);
        }
        if (cooldownMs < 0) {
            errors.add("cooldownMs must be >= 0");
        }
        if (listenWindowSeconds < 0) {
            errors.add("listenWindowSeconds must be >= 0");
        }
        for (MatchRule rule : rules) {
            String err = rule.validate();
            if (err != null) {
                errors.add(err);
            }
        }
        for (MatchRule rule : excludeRules) {
            String err = rule.validate();
            if (err != null) {
                errors.add("Exclude rule: " + err);
            }
        }
        for (ServerProfile server : servers) {
            if (server.host().isBlank()) {
                errors.add("Server profile host cannot be blank");
            }
            for (MatchRule rule : server.customRules()) {
                String err = rule.validate();
                if (err != null) {
                    errors.add("Server '" + server.host() + "': " + err);
                }
            }
        }
        return errors;
    }

    /**
     * Normalizes values loaded from disk so hand-edited configs stay within safe bounds.
     */
    public EarlyLoginConfig normalized() {
        int clampedMax = Math.max(MIN_MAX_SENDS, Math.min(MAX_MAX_SENDS, maxSendsPerConnection));
        long clampedCooldown = Math.max(0L, cooldownMs);
        int clampedWindow = Math.max(0, listenWindowSeconds);
        return new EarlyLoginConfig(
            enabled,
            clampedMax,
            clampedCooldown,
            clampedWindow,
            rearmOnServerSwitch,
            checkSystemChat,
            checkActionBar,
            checkTitle,
            checkSubtitle,
            logSafeStatus,
            rules,
            excludeRules,
            servers
        );
    }

    public record CompiledRule(MatchRule rule, String lowerKeyword, Pattern compiledRegex) {
        public boolean matches(String text, String lowerText) {
            if (!rule.enabled()) {
                return false;
            }
            if (rule.type() == MatchType.KEYWORD) {
                return !lowerKeyword.isEmpty() && lowerText.contains(lowerKeyword);
            }
            return compiledRegex != null && compiledRegex.matcher(text).find();
        }
    }

    /**
     * Immutable snapshot holding pre-compiled regexes so the Netty IO thread
     * never compiles regex patterns or acquires locks.
     */
    public record CompiledSnapshot(
        EarlyLoginConfig config,
        List<CompiledRule> globalRules,
        List<CompiledRule> excludeRules,
        Map<ServerProfile, List<CompiledRule>> serverCustomRules
    ) {
        public static CompiledSnapshot compile(EarlyLoginConfig config) {
            EarlyLoginConfig safe = config == null ? defaults() : config;
            List<CompiledRule> global = compileList(safe.rules());
            List<CompiledRule> exclude = compileList(safe.excludeRules());
            Map<ServerProfile, List<CompiledRule>> serverMap = new IdentityHashMap<>();
            for (ServerProfile server : safe.servers()) {
                if (!server.customRules().isEmpty()) {
                    serverMap.put(server, compileList(server.customRules()));
                }
            }
            return new CompiledSnapshot(safe, global, exclude, serverMap);
        }

        private static List<CompiledRule> compileList(List<MatchRule> rawRules) {
            List<CompiledRule> compiled = new ArrayList<>(rawRules.size());
            for (MatchRule rule : rawRules) {
                if (!rule.enabled() || rule.pattern().isBlank()) {
                    continue;
                }
                if (rule.type() == MatchType.KEYWORD) {
                    compiled.add(new CompiledRule(rule, rule.pattern().toLowerCase(Locale.ROOT), null));
                } else {
                    try {
                        compiled.add(new CompiledRule(rule, "", rule.compile()));
                    } catch (PatternSyntaxException ignored) {
                        // Skip broken regex safely so Netty thread never throws.
                    }
                }
            }
            return List.copyOf(compiled);
        }
    }
}
