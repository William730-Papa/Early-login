package io.github.william730papa.earlylogin.core;

import io.github.william730papa.earlylogin.config.EarlyLoginConfig;
import io.github.william730papa.earlylogin.config.MatchRule;
import io.github.william730papa.earlylogin.config.MatchType;
import io.github.william730papa.earlylogin.config.ServerProfile;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PromptDetectorTest {

    private static EarlyLoginConfig.CompiledSnapshot defaultSnapshot() {
        return EarlyLoginConfig.CompiledSnapshot.compile(EarlyLoginConfig.defaults());
    }

    @Test
    void matchesRealEnglishAndChineseLoginPromptsAndStripsColorCodes() {
        var snap = defaultSnapshot();

        assertTrue(PromptDetector.detect(snap, null, "Use /login <password> to authenticate.").matched());
        assertTrue(PromptDetector.detect(snap, null, "§e请输入 §b/login <密码> §e进行登录").matched());
        assertTrue(PromptDetector.detect(snap, null, "§a请先登录").matched());
        assertTrue(PromptDetector.detect(snap, null, "您尚未登录，请使用 /l 密码").matched());
        assertTrue(PromptDetector.detect(snap, null, "Please login to play!").matched());
        assertTrue(PromptDetector.detect(snap, null, "Please log in first.").matched());
        assertTrue(PromptDetector.detect(snap, null, "Please authenticate").matched());
    }

    @Test
    void excludesSuccessErrorAndAutoLoginSelfMessages() {
        var snap = defaultSnapshot();

        assertFalse(PromptDetector.detect(snap, null, "Welcome! Login successful.").matched());
        assertFalse(PromptDetector.detect(snap, null, "You are now logged in.").matched());
        assertFalse(PromptDetector.detect(snap, null, "Already authenticated.").matched());
        assertFalse(PromptDetector.detect(snap, null, "Authenticated successfully!").matched());
        assertFalse(PromptDetector.detect(snap, null, "Authentication failed. Please try again.").matched());
        assertFalse(PromptDetector.detect(snap, null, "Wrong password! Use /login <password>").matched());
        assertFalse(PromptDetector.detect(snap, null, "登录成功，欢迎回来！").matched());
        assertFalse(PromptDetector.detect(snap, null, "您已登录").matched());
        assertFalse(PromptDetector.detect(snap, null, "密码错误，请重新输入 /login <密码>").matched());
        assertFalse(PromptDetector.detect(snap, null, "Own a legitimate account? Use /online after logging in.").matched());
        assertFalse(PromptDetector.detect(snap, null, "[AutoLogin] Sending login command...").matched());
        assertFalse(PromptDetector.detect(snap, null, "[earlylogin] Please login").matched());
    }

    @Test
    void serverCustomRulesOverrideGlobalPositiveRulesButRespectExcludes() {
        ServerProfile server = new ServerProfile(
            true,
            "play.example.com:25565",
            "",
            "/login $p",
            "obf1:dummy",
            List.of(new MatchRule(true, MatchType.KEYWORD, "secret gate", "Custom Gate"))
        );
        EarlyLoginConfig cfg = new EarlyLoginConfig(
            true, 1, 3000L, 180, false,
            true, true, true, true, true,
            EarlyLoginConfig.defaultRules(),
            EarlyLoginConfig.defaultExcludeRules(),
            List.of(server)
        );
        var snap = EarlyLoginConfig.CompiledSnapshot.compile(cfg);

        assertTrue(PromptDetector.detect(snap, server, "Open the SECRET GATE now").matched());
        assertFalse(PromptDetector.detect(snap, server, "Use /login <password> to authenticate.").matched());
        assertTrue(PromptDetector.detect(snap, server, "secret gate — already authenticated").excluded());
    }

    @Test
    void invalidRegexDoesNotThrowWhenCompilingSnapshot() {
        EarlyLoginConfig cfg = new EarlyLoginConfig(
            true, 1, 3000L, 180, false,
            true, true, true, true, true,
            List.of(
                new MatchRule(true, MatchType.REGEX, "[broken", "Bad"),
                new MatchRule(true, MatchType.KEYWORD, "use /login", "Good")
            ),
            List.of(),
            List.of()
        );
        var snap = EarlyLoginConfig.CompiledSnapshot.compile(cfg);
        assertTrue(PromptDetector.detect(snap, null, "Use /login <pw>").matched());
    }
}
