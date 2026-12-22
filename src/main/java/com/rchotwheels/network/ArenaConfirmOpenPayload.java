package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.ClientArenaConfirmHandler;
import com.rchotwheels.world.ArenaSiteValidator;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent from server to client when a player right-clicks ground with an Arena Blueprint,
 * delivering the exact footprint scan results to show the Cancel / Proceed confirmation popup.
 */
public record ArenaConfirmOpenPayload(
        BlockPos stakePos,
        int facing2D,
        String arenaTypeId,
        boolean mainHand,
        int structureBlocks,
        int containerBlocks,
        int entityCount,
        int unloadedChunks,
        boolean hasBeds,
        boolean hasExistingArena,
        int minX,
        int minZ,
        int maxX,
        int maxZ
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ArenaConfirmOpenPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("arena_confirm_open"));

    public static final StreamCodec<ByteBuf, ArenaConfirmOpenPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public ArenaConfirmOpenPayload decode(ByteBuf buf) {
            BlockPos stakePos = BlockPos.STREAM_CODEC.decode(buf);
            int facing2D = ByteBufCodecs.VAR_INT.decode(buf);
            String arenaTypeId = ByteBufCodecs.STRING_UTF8.decode(buf);
            boolean mainHand = ByteBufCodecs.BOOL.decode(buf);
            int structureBlocks = ByteBufCodecs.VAR_INT.decode(buf);
            int containerBlocks = ByteBufCodecs.VAR_INT.decode(buf);
            int entityCount = ByteBufCodecs.VAR_INT.decode(buf);
            int unloadedChunks = ByteBufCodecs.VAR_INT.decode(buf);
            boolean hasBeds = ByteBufCodecs.BOOL.decode(buf);
            boolean hasExistingArena = ByteBufCodecs.BOOL.decode(buf);
            int minX = ByteBufCodecs.VAR_INT.decode(buf);
            int minZ = ByteBufCodecs.VAR_INT.decode(buf);
            int maxX = ByteBufCodecs.VAR_INT.decode(buf);
            int maxZ = ByteBufCodecs.VAR_INT.decode(buf);
            return new ArenaConfirmOpenPayload(
                    stakePos, facing2D, arenaTypeId, mainHand,
                    structureBlocks, containerBlocks, entityCount, unloadedChunks,
                    hasBeds, hasExistingArena, minX, minZ, maxX, maxZ
            );
        }

        @Override
        public void encode(ByteBuf buf, ArenaConfirmOpenPayload value) {
            BlockPos.STREAM_CODEC.encode(buf, value.stakePos());
            ByteBufCodecs.VAR_INT.encode(buf, value.facing2D());
            ByteBufCodecs.STRING_UTF8.encode(buf, value.arenaTypeId());
            ByteBufCodecs.BOOL.encode(buf, value.mainHand());
            ByteBufCodecs.VAR_INT.encode(buf, value.structureBlocks());
            ByteBufCodecs.VAR_INT.encode(buf, value.containerBlocks());
            ByteBufCodecs.VAR_INT.encode(buf, value.entityCount());
            ByteBufCodecs.VAR_INT.encode(buf, value.unloadedChunks());
            ByteBufCodecs.BOOL.encode(buf, value.hasBeds());
            ByteBufCodecs.BOOL.encode(buf, value.hasExistingArena());
            ByteBufCodecs.VAR_INT.encode(buf, value.minX());
            ByteBufCodecs.VAR_INT.encode(buf, value.minZ());
            ByteBufCodecs.VAR_INT.encode(buf, value.maxX());
            ByteBufCodecs.VAR_INT.encode(buf, value.maxZ());
        }
    };

    public static ArenaConfirmOpenPayload fromReport(
            BlockPos stakePos, Direction facing, String arenaTypeId, boolean mainHand,
            ArenaSiteValidator.ValidationReport report) {
        return new ArenaConfirmOpenPayload(
                stakePos,
                facing.get2DDataValue(),
                arenaTypeId,
                mainHand,
                report.structureBlocks(),
                report.containerBlocks(),
                report.entityCount(),
                report.unloadedChunks(),
                report.hasBeds(),
                report.hasExistingArena(),
                report.minX(),
                report.minZ(),
                report.maxX(),
                report.maxZ()
        );
    }

    public ArenaSiteValidator.RiskLevel riskLevel() {
        if (containerBlocks > 0 || hasBeds || hasExistingArena || structureBlocks >= 25) {
            return ArenaSiteValidator.RiskLevel.DANGER;
        }
        if (structureBlocks > 0 || entityCount > 0 || unloadedChunks > 0) {
            return ArenaSiteValidator.RiskLevel.CAUTION;
        }
        return ArenaSiteValidator.RiskLevel.SAFE;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(ArenaConfirmOpenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientArenaConfirmHandler.open(payload));
    }
}
