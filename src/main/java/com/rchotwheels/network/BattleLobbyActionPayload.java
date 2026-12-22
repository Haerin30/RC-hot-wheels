package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.event.BattleEventManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record BattleLobbyActionPayload(UUID organizerUuid, int actionId) implements CustomPacketPayload {
    public static final int ACTION_JOIN = 0;
    public static final int ACTION_LEAVE = 1;
    public static final int ACTION_TOGGLE_READY = 2;
    public static final int ACTION_MODE_NEXT = 3;
    public static final int ACTION_MODE_PREV = 4;
    public static final int ACTION_START_BATTLE = 5;
    public static final int ACTION_CANCEL_LOBBY = 6;
    public static final int ACTION_CLOSE_VIEW = 7;

    public static final CustomPacketPayload.Type<BattleLobbyActionPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("battle_lobby_action"));

    public static final StreamCodec<ByteBuf, BattleLobbyActionPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, BattleLobbyActionPayload::organizerUuid,
            ByteBufCodecs.VAR_INT, BattleLobbyActionPayload::actionId,
            BattleLobbyActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(BattleLobbyActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BattleEventManager.handleLobbyAction(player, payload.organizerUuid(), payload.actionId());
            }
        });
    }
}
