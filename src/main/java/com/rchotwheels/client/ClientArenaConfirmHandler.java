package com.rchotwheels.client;

import com.rchotwheels.network.ArenaConfirmOpenPayload;
import net.minecraft.client.Minecraft;

/**
 * Client-only bridge to open the Arena Blueprint confirmation screen without loading client classes on a dedicated server.
 */
public final class ClientArenaConfirmHandler {
    private ClientArenaConfirmHandler() {}

    public static void open(ArenaConfirmOpenPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new ArenaBlueprintConfirmScreen(payload));
        }
    }
}
