package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.ClientRaceHudState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record RaceHudPayload(
        boolean active,
        int countdownTicks,
        int lap,
        int totalLaps,
        int progressPercent,
        int elapsedTicks,
        int playerRank,
        List<RacerEntry> entries
) implements CustomPacketPayload {

    public record RacerEntry(
            int rank,
            String name,
            String variantId,
            int gapMeters,
            boolean isPlayer
    ) {
        public static final StreamCodec<ByteBuf, RacerEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, RacerEntry::rank,
                ByteBufCodecs.STRING_UTF8, RacerEntry::name,
                ByteBufCodecs.STRING_UTF8, RacerEntry::variantId,
                ByteBufCodecs.VAR_INT, RacerEntry::gapMeters,
                ByteBufCodecs.BOOL, RacerEntry::isPlayer,
                RacerEntry::new
        );
    }

    public static final CustomPacketPayload.Type<RaceHudPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("race_hud"));

    public static final StreamCodec<ByteBuf, RaceHudPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public RaceHudPayload decode(ByteBuf buf) {
            boolean active = ByteBufCodecs.BOOL.decode(buf);
            int countdown = ByteBufCodecs.VAR_INT.decode(buf);
            int lap = ByteBufCodecs.VAR_INT.decode(buf);
            int totalLaps = ByteBufCodecs.VAR_INT.decode(buf);
            int pct = ByteBufCodecs.VAR_INT.decode(buf);
            int elapsed = ByteBufCodecs.VAR_INT.decode(buf);
            int rank = ByteBufCodecs.VAR_INT.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<RacerEntry> list = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                list.add(RacerEntry.STREAM_CODEC.decode(buf));
            }
            return new RaceHudPayload(active, countdown, lap, totalLaps, pct, elapsed, rank, list);
        }

        @Override
        public void encode(ByteBuf buf, RaceHudPayload value) {
            ByteBufCodecs.BOOL.encode(buf, value.active());
            ByteBufCodecs.VAR_INT.encode(buf, value.countdownTicks());
            ByteBufCodecs.VAR_INT.encode(buf, value.lap());
            ByteBufCodecs.VAR_INT.encode(buf, value.totalLaps());
            ByteBufCodecs.VAR_INT.encode(buf, value.progressPercent());
            ByteBufCodecs.VAR_INT.encode(buf, value.elapsedTicks());
            ByteBufCodecs.VAR_INT.encode(buf, value.playerRank());
            ByteBufCodecs.VAR_INT.encode(buf, value.entries().size());
            for (RacerEntry entry : value.entries()) {
                RacerEntry.STREAM_CODEC.encode(buf, entry);
            }
        }
    };

    public static RaceHudPayload inactive() {
        return new RaceHudPayload(false, 0, 1, 3, 0, 0, 1, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(RaceHudPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientRaceHudState.update(payload));
    }
}
