package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.event.RaceEventManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * Client -> Server action packet sent from the Race Setup & Multiplayer Lobby popup.
 */
public record RaceLobbyActionPayload(
        UUID organizerUuid,
        int actionId
) implements CustomPacketPayload {

    public static final int ACTION_JOIN = 0;
    public static final int ACTION_LEAVE = 1;
    public static final int ACTION_TOGGLE_READY = 2;
    public static final int ACTION_MODE_NEXT = 3;
    public static final int ACTION_MODE_PREV = 4;
    public static final int ACTION_LAPS_INC = 5;
    public static final int ACTION_LAPS_DEC = 6;
    public static final int ACTION_START_RACE = 7;
    public static final int ACTION_CANCEL_LOBBY = 8;
    public static final int ACTION_CLOSE_VIEW = 9;

    public static final CustomPacketPayload.Type<RaceLobbyActionPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("race_lobby_action"));

    public static final StreamCodec<ByteBuf, RaceLobbyActionPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, RaceLobbyActionPayload::organizerUuid,
            ByteBufCodecs.VAR_INT, RaceLobbyActionPayload::actionId,
            RaceLobbyActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RaceLobbyActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                RaceEventManager.handleLobbyAction(player, payload.organizerUuid(), payload.actionId());
            }
        });
    }
}
