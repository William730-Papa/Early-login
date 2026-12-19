package io.github.william730papa.earlylogin.core;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe per-connection guard enforcing max sends, cooldown, and post-connect listen window.
 */
public final class ConnectionLoginState {

    private static final long UNSET = 0L;

    private final AtomicInteger sentCount = new AtomicInteger(0);
    private final AtomicLong lastSentNanos = new AtomicLong(UNSET);
    private final AtomicLong playStartNanos = new AtomicLong(UNSET);

    public void markPlayStarted() {
        markPlayStarted(System.nanoTime());
    }

    public void markPlayStarted(long nowNanos) {
        long normalized = nowNanos == UNSET ? 1L : nowNanos;
        playStartNanos.compareAndSet(UNSET, normalized);
    }

    public boolean tryAcquire(int maxSends, long cooldownMs, int listenWindowSeconds) {
        return tryAcquire(maxSends, cooldownMs, listenWindowSeconds, System.nanoTime());
    }

    public boolean tryAcquire(int maxSends, long cooldownMs, int listenWindowSeconds, long nowNanos) {
        if (maxSends <= 0) {
            return false;
        }
        if (listenWindowSeconds > 0) {
            long start = playStartNanos.get();
            if (start != UNSET) {
                long elapsed = nowNanos - start;
                long limit = TimeUnit.SECONDS.toNanos(listenWindowSeconds);
                if (elapsed > limit) {
                    return false;
                }
            }
        }

        long cooldownNanos = Math.max(0L, cooldownMs) * 1_000_000L;
        while (true) {
            int currentSent = sentCount.get();
            if (currentSent >= maxSends) {
                return false;
            }
            long last = lastSentNanos.get();
            if (last != UNSET && cooldownNanos > 0L && (nowNanos - last) < cooldownNanos) {
                return false;
            }
            if (sentCount.compareAndSet(currentSent, currentSent + 1)) {
                lastSentNanos.set(nowNanos == UNSET ? 1L : nowNanos);
                return true;
            }
        }
    }

    public void reset() {
        sentCount.set(0);
        lastSentNanos.set(UNSET);
        playStartNanos.set(UNSET);
    }

    public void resetForServerSwitch(boolean rearmOnServerSwitch) {
        resetForServerSwitch(rearmOnServerSwitch, System.nanoTime());
    }

    public void resetForServerSwitch(boolean rearmOnServerSwitch, long nowNanos) {
        if (rearmOnServerSwitch) {
            reset();
            markPlayStarted(nowNanos);
        }
    }

    public int sentCount() {
        return sentCount.get();
    }
}
