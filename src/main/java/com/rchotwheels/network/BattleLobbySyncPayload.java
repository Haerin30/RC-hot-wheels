package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.ClientBattleLobbyHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record BattleLobbySyncPayload(
        boolean open,
        UUID organizerUuid,
        String arenaName,
        String modeId,
        boolean viewerIsHost,
        boolean viewerJoined,
        boolean viewerReady,
        boolean viewerHasVehicle,
        String statusHint,
        List<LobbyEntry> players
) implements CustomPacketPayload {

    public record LobbyEntry(
            UUID playerUuid,
            String playerName,
            String vehicleVariantId,
            boolean hasVehicle,
            boolean ready,
            boolean isHost
    ) {
        public static final StreamCodec<ByteBuf, LobbyEntry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, LobbyEntry::playerUuid,
                ByteBufCodecs.STRING_UTF8, LobbyEntry::playerName,
                ByteBufCodecs.STRING_UTF8, LobbyEntry::vehicleVariantId,
                ByteBufCodecs.BOOL, LobbyEntry::hasVehicle,
                ByteBufCodecs.BOOL, LobbyEntry::ready,
                ByteBufCodecs.BOOL, LobbyEntry::isHost,
                LobbyEntry::new
        );
    }

    public static final CustomPacketPayload.Type<BattleLobbySyncPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("battle_lobby_sync"));

    public static final StreamCodec<ByteBuf, BattleLobbySyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BattleLobbySyncPayload decode(ByteBuf buf) {
            boolean open = ByteBufCodecs.BOOL.decode(buf);
            UUID org = UUIDUtil.STREAM_CODEC.decode(buf);
            String arena = ByteBufCodecs.STRING_UTF8.decode(buf);
            String mode = ByteBufCodecs.STRING_UTF8.decode(buf);
            boolean host = ByteBufCodecs.BOOL.decode(buf);
            boolean joined = ByteBufCodecs.BOOL.decode(buf);
            boolean ready = ByteBufCodecs.BOOL.decode(buf);
            boolean hasVeh = ByteBufCodecs.BOOL.decode(buf);
            String hint = ByteBufCodecs.STRING_UTF8.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<LobbyEntry> list = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                list.add(LobbyEntry.STREAM_CODEC.decode(buf));
            }
            return new BattleLobbySyncPayload(open, org, arena, mode, host, joined, ready, hasVeh, hint, list);
        }

        @Override
        public void encode(ByteBuf buf, BattleLobbySyncPayload v) {
            ByteBufCodecs.BOOL.encode(buf, v.open());
            UUIDUtil.STREAM_CODEC.encode(buf, v.organizerUuid());
            ByteBufCodecs.STRING_UTF8.encode(buf, v.arenaName());
            ByteBufCodecs.STRING_UTF8.encode(buf, v.modeId());
            ByteBufCodecs.BOOL.encode(buf, v.viewerIsHost());
            ByteBufCodecs.BOOL.encode(buf, v.viewerJoined());
            ByteBufCodecs.BOOL.encode(buf, v.viewerReady());
            ByteBufCodecs.BOOL.encode(buf, v.viewerHasVehicle());
            ByteBufCodecs.STRING_UTF8.encode(buf, v.statusHint());
            ByteBufCodecs.VAR_INT.encode(buf, v.players().size());
            for (LobbyEntry e : v.players()) {
                LobbyEntry.STREAM_CODEC.encode(buf, e);
            }
        }
    };

    public static BattleLobbySyncPayload closed(UUID organizerUuid) {
        return new BattleLobbySyncPayload(false, organizerUuid, "", "skirmish_ai",
                false, false, false, false, "", List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(BattleLobbySyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientBattleLobbyHandler.handleSync(payload));
    }
}
