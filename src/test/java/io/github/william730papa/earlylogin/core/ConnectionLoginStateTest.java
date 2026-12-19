package io.github.william730papa.earlylogin.core;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ConnectionLoginStateTest {

    @Test
    void enforcesMaxSendsAndCooldown() {
        ConnectionLoginState state = new ConnectionLoginState();
        long t0 = 1_000_000_000L;
        state.markPlayStarted(t0);

        assertTrue(state.tryAcquire(2, 3000L, 180, t0 + TimeUnit.SECONDS.toNanos(1)));
        assertFalse(state.tryAcquire(2, 3000L, 180, t0 + TimeUnit.SECONDS.toNanos(2)));
        assertTrue(state.tryAcquire(2, 3000L, 180, t0 + TimeUnit.SECONDS.toNanos(5)));
        assertFalse(state.tryAcquire(2, 3000L, 180, t0 + TimeUnit.SECONDS.toNanos(20)));
    }

    @Test
    void enforcesListenWindowAndAllowsZeroForUnlimited() {
        ConnectionLoginState state = new ConnectionLoginState();
        long t0 = 10_000_000_000L;
        state.markPlayStarted(t0);

        assertFalse(state.tryAcquire(1, 0L, 180, t0 + TimeUnit.SECONDS.toNanos(181)));
        assertTrue(state.tryAcquire(1, 0L, 180, t0 + TimeUnit.SECONDS.toNanos(179)));

        state.reset();
        state.markPlayStarted(t0);
        assertTrue(state.tryAcquire(1, 0L, 0, t0 + TimeUnit.HOURS.toNanos(5)));
    }

    @Test
    void resetForServerSwitchHonorsRearmFlagWhileFullResetAlwaysClears() {
        ConnectionLoginState state = new ConnectionLoginState();
        long t0 = 1_000_000_000L;
        state.markPlayStarted(t0);
        assertTrue(state.tryAcquire(1, 0L, 180, t0));

        state.resetForServerSwitch(false, t0 + TimeUnit.SECONDS.toNanos(10));
        assertFalse(state.tryAcquire(1, 0L, 180, t0 + TimeUnit.SECONDS.toNanos(11)));

        state.resetForServerSwitch(true, t0 + TimeUnit.SECONDS.toNanos(20));
        assertTrue(state.tryAcquire(1, 0L, 180, t0 + TimeUnit.SECONDS.toNanos(21)));

        state.reset();
        state.markPlayStarted(t0 + TimeUnit.SECONDS.toNanos(30));
        assertTrue(state.tryAcquire(1, 0L, 180, t0 + TimeUnit.SECONDS.toNanos(31)));
    }

    @Test
    void markPlayStartedDoesNotOverwriteStartTimeUntilReset() {
        ConnectionLoginState state = new ConnectionLoginState();
        long t0 = 1_000_000_000L;
        state.markPlayStarted(t0);
        state.markPlayStarted(t0 + TimeUnit.SECONDS.toNanos(150));

        assertFalse(state.tryAcquire(1, 0L, 180, t0 + TimeUnit.SECONDS.toNanos(181)));
    }
}
