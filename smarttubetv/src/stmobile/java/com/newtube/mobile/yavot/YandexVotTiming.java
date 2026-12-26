package com.newtube.mobile.yavot;

/** Timing policy ported from YaVoT v1.1.4 (GPL-3.0-or-later). */
public final class YandexVotTiming {
    public static final int DEFAULT_POLL_DELAY_SECONDS = 10;
    public static final int MAX_POLL_DELAY_SECONDS = 15;
    private YandexVotTiming() {}
    public static int pollDelaySeconds(int remaining) {
        return remaining <= 0 ? DEFAULT_POLL_DELAY_SECONDS : Math.max(1, Math.min(remaining, MAX_POLL_DELAY_SECONDS));
    }
    public static int estimateOrDefault(int remaining, int fallback) {
        return remaining > 0 ? remaining : Math.max(1, fallback);
    }
    public static long tightenDeadlineMs(long now, long deadline, int estimateSeconds) {
        long candidate = now + Math.max(1, estimateSeconds) * 1000L;
        return deadline < 0 ? candidate : Math.min(deadline, candidate);
    }
    public static int roundedDisplayMinutes(int seconds) {
        return Math.max(1, (Math.max(1, seconds) + 59) / 60);
    }
}
