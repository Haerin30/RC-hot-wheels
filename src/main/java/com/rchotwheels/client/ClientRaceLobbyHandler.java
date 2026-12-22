package com.rchotwheels.client;

import com.rchotwheels.network.RaceLobbySyncPayload;
import net.minecraft.client.Minecraft;

/**
 * Client-only bridge for opening, updating, or closing the Race Setup & Multiplayer Lobby popup.
 */
public final class ClientRaceLobbyHandler {
    private ClientRaceLobbyHandler() {}

    public static void handleSync(RaceLobbySyncPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (!payload.open()) {
            if (mc.screen instanceof RaceLobbyScreen screen
                    && screen.getOrganizerUuid().equals(payload.organizerUuid())) {
                screen.closeFromServer();
            }
            return;
        }

        if (mc.screen instanceof RaceLobbyScreen screen
                && screen.getOrganizerUuid().equals(payload.organizerUuid())) {
            screen.updateState(payload);
        } else {
            mc.setScreen(new RaceLobbyScreen(payload));
        }
    }
}
