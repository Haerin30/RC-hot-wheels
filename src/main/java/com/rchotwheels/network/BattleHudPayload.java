package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.ClientBattleHudState;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record BattleHudPayload(
        boolean active,
        int countdownTicks,
        int elapsedTicks,
        int aliveCount,
        int totalCount,
        List<CombatantEntry> entries
) implements CustomPacketPayload {

    public record CombatantEntry(
            String name,
            String variantId,
            int lives,
            int kills,
            boolean isSelf
    ) {
        public static final StreamCodec<ByteBuf, CombatantEntry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, CombatantEntry::name,
                ByteBufCodecs.STRING_UTF8, CombatantEntry::variantId,
                ByteBufCodecs.VAR_INT, CombatantEntry::lives,
                ByteBufCodecs.VAR_INT, CombatantEntry::kills,
                ByteBufCodecs.BOOL, CombatantEntry::isSelf,
                CombatantEntry::new
        );
    }

    public static final CustomPacketPayload.Type<BattleHudPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("battle_hud"));

    public static final StreamCodec<ByteBuf, BattleHudPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BattleHudPayload decode(ByteBuf buf) {
            boolean active = ByteBufCodecs.BOOL.decode(buf);
            int cd = ByteBufCodecs.VAR_INT.decode(buf);
            int el = ByteBufCodecs.VAR_INT.decode(buf);
            int alive = ByteBufCodecs.VAR_INT.decode(buf);
            int total = ByteBufCodecs.VAR_INT.decode(buf);
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<CombatantEntry> list = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                list.add(CombatantEntry.STREAM_CODEC.decode(buf));
            }
            return new BattleHudPayload(active, cd, el, alive, total, list);
        }

        @Override
        public void encode(ByteBuf buf, BattleHudPayload v) {
            ByteBufCodecs.BOOL.encode(buf, v.active());
            ByteBufCodecs.VAR_INT.encode(buf, v.countdownTicks());
            ByteBufCodecs.VAR_INT.encode(buf, v.elapsedTicks());
            ByteBufCodecs.VAR_INT.encode(buf, v.aliveCount());
            ByteBufCodecs.VAR_INT.encode(buf, v.totalCount());
            ByteBufCodecs.VAR_INT.encode(buf, v.entries().size());
            for (CombatantEntry e : v.entries()) {
                CombatantEntry.STREAM_CODEC.encode(buf, e);
            }
        }
    };

    public static BattleHudPayload inactive() {
        return new BattleHudPayload(false, 0, 0, 0, 0, List.of());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(BattleHudPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientBattleHudState.update(payload));
    }
}
