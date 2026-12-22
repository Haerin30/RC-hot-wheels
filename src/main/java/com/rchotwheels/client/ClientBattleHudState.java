package com.rchotwheels.client;

import com.rchotwheels.network.BattleHudPayload;
import org.jetbrains.annotations.Nullable;

public final class ClientBattleHudState {
    private static @Nullable BattleHudPayload current = null;

    private ClientBattleHudState() {}

    public static void update(BattleHudPayload payload) {
        current = payload.active() ? payload : null;
    }

    public static @Nullable BattleHudPayload getCurrent() {
        return current;
    }

    public static void clear() {
        current = null;
    }
}
