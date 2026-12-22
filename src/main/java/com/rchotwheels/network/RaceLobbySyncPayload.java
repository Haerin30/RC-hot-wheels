package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.ClientRaceLobbyHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server -> Client live state packet for the Race Setup & Multiplayer Lobby popup.
 * Opening or updating a lobby pushes this snapshot to every player viewing the lobby.
 */
public record RaceLobbySyncPayload(
        boolean open,
        UUID organizerUuid,
        String arenaName,
        String modeId,
        int laps,
        boolean viewerIsHost,
        boolean viewerJoined,
        boolean viewerReady,
        boolean viewerHasCar,
        String statusHint,
        List<LobbyPlayerEntry> players
) implements CustomPacketPayload {

    public record LobbyPlayerEntry(
            UUID playerUuid,
            String playerName,
            String carVariantId,
            boolean hasCar,
            boolean ready,
            boolean isHost
    ) {
        public static final StreamCodec<ByteBuf, LobbyPlayerEntry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, LobbyPlayerEntry::playerUuid,
                ByteBufCodecs.STRING_UTF8, LobbyPlayerEntry::playerName,
                ByteBufCodecs.STRING_UTF8, LobbyPlayerEntry::carVariantId,
                ByteBufCodecs.BOOL, LobbyPlayerEntry::hasCar,
                ByteBufCodecs.BOOL, LobbyPlayerEntry::ready,
                ByteBufCodecs.BOOL, LobbyPlayerEntry::isHost,
                LobbyPlayerEntry::new
        );
    }

    public static final CustomPacketPayload.Type<RaceLobbySyncPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("race_lobby_sync"));

    public static final StreamCodec<ByteBuf, RaceLobbySyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public RaceLobbySyncPayload decode(ByteBuf buf) {
            boolean open = ByteBufCodecs.BOOL.decode(buf);
            UUID organizerUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            String arenaName = ByteBufCodecs.STRING_UTF8.decode(buf);
            String modeId = ByteBufCodecs.STRING_UTF8.decode(buf);
            int laps = ByteBufCodecs.VAR_INT.decode(buf);
            boolean viewerIsHost = ByteBufCodecs.BOOL.decode(buf);
            boolean viewerJoined = ByteBufCodecs.BOOL.decode(buf);
            boolean viewerReady = ByteBufCodecs.BOOL.decode(buf);
            boolean viewerHasCar = ByteBufCodecs.BOOL.decode(buf);
            String statusHint = ByteBufCodecs.STRING_UTF8.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<LobbyPlayerEntry> players = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                players.add(LobbyPlayerEntry.STREAM_CODEC.decode(buf));
            }
            return new RaceLobbySyncPayload(
                    open, organizerUuid, arenaName, modeId, laps,
                    viewerIsHost, viewerJoined, viewerReady, viewerHasCar,
                    statusHint, players
            );
        }

        @Override
        public void encode(ByteBuf buf, RaceLobbySyncPayload value) {
            ByteBufCodecs.BOOL.encode(buf, value.open());
            UUIDUtil.STREAM_CODEC.encode(buf, value.organizerUuid());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.arenaName());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.modeId());
            ByteBufCodecs.VAR_INT.encode(buf, value.laps());
            ByteBufCodecs.BOOL.encode(buf, value.viewerIsHost());
            ByteBufCodecs.BOOL.encode(buf, value.viewerJoined());
            ByteBufCodecs.BOOL.encode(buf, value.viewerReady());
            ByteBufCodecs.BOOL.encode(buf, value.viewerHasCar());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.statusHint());
            ByteBufCodecs.VAR_INT.encode(buf, value.players().size());
            for (LobbyPlayerEntry entry : value.players()) {
                LobbyPlayerEntry.STREAM_CODEC.encode(buf, entry);
            }
        }
    };

    public static RaceLobbySyncPayload closed(UUID organizerUuid) {
        return new RaceLobbySyncPayload(
                false, organizerUuid, "", "grand_prix", 3,
                false, false, false, false, "", List.of()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(RaceLobbySyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientRaceLobbyHandler.handleSync(payload));
    }
}
