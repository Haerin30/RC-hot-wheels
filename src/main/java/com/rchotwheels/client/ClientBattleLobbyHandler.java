package com.rchotwheels.client;

import com.rchotwheels.network.BattleLobbySyncPayload;
import net.minecraft.client.Minecraft;

public final class ClientBattleLobbyHandler {
    private ClientBattleLobbyHandler() {}

    public static void handleSync(BattleLobbySyncPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!payload.open()) {
            if (mc.screen instanceof BattleLobbyScreen screen
                    && screen.getOrganizerUuid().equals(payload.organizerUuid())) {
                screen.closeFromServer();
            }
            return;
        }
        if (mc.screen instanceof BattleLobbyScreen screen
                && screen.getOrganizerUuid().equals(payload.organizerUuid())) {
            screen.updateState(payload);
        } else {
            mc.setScreen(new BattleLobbyScreen(payload));
        }
    }
}
