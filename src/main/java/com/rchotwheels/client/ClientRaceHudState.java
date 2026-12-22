package com.rchotwheels.client;

import com.rchotwheels.network.RaceHudPayload;
import org.jetbrains.annotations.Nullable;

public final class ClientRaceHudState {
    private static @Nullable RaceHudPayload current = null;
    private static long lastUpdateNanos = 0L;

    private ClientRaceHudState() {}

    public static void update(RaceHudPayload payload) {
        if (!payload.active()) {
            current = null;
            lastUpdateNanos = 0L;
        } else {
            current = payload;
            lastUpdateNanos = System.nanoTime();
        }
    }

    public static void clear() {
        current = null;
        lastUpdateNanos = 0L;
    }

    public static @Nullable RaceHudPayload getCurrent() {
        return current;
    }

    public static boolean isRaceActive() {
        return current != null && current.active();
    }

    /**
     * Smoothly interpolates elapsed race seconds between server packets so centiseconds tick fluidly!
     */
    public static double getSmoothElapsedSeconds() {
        if (current == null || current.countdownTicks() > 0) {
            return 0.0;
        }
        double baseSec = current.elapsedTicks() / 20.0;
        double sinceUpdate = Math.min(0.25, (System.nanoTime() - lastUpdateNanos) / 1_000_000_000.0);
        return baseSec + sinceUpdate;
    }
}
