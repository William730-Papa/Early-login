package io.github.william730papa.earlylogin.core;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CommandFormatterTest {

    @Test
    void stripsSingleLeadingSlashAndReplacesPlaceholdersLiterally() {
        assertEquals(Optional.of("login secret"), CommandFormatter.format("/login $p", "secret"));
        assertEquals(Optional.of("login secret"), CommandFormatter.format("  login {password}", "secret"));
        assertEquals(Optional.of("l a$1\\b{password}c"), CommandFormatter.format("/l $p", "a$1\\b{password}c"));
    }

    @Test
    void rejectsEmptyPasswordResultOrControlCharacters() {
        assertEquals(Optional.empty(), CommandFormatter.format("/login $p", ""));
        assertEquals(Optional.empty(), CommandFormatter.format("/login $p", null));
        assertEquals(Optional.empty(), CommandFormatter.format("   ", "secret"));
        assertEquals(Optional.empty(), CommandFormatter.format("/", "secret"));
        assertEquals(Optional.empty(), CommandFormatter.format("/login $p", "bad\nline"));
        assertEquals(Optional.empty(), CommandFormatter.format("/login $p", "bad\rline"));
        assertEquals(Optional.empty(), CommandFormatter.format("/login $p", "bad\0char"));
    }

    @Test
    void rejectsDoubleSlashOrMissingPlaceholder() {
        assertEquals(Optional.of("/login secret"), CommandFormatter.format("//login $p", "secret"));
        assertEquals(Optional.empty(), CommandFormatter.format("/login", "secret"));
    }

    @Test
    void maskedPreviewNeverRevealsSecret() {
        assertEquals("/login ******", CommandFormatter.formatMasked("/login $p"));
        assertEquals("/l ******", CommandFormatter.formatMasked("l {password}"));
    }
}
