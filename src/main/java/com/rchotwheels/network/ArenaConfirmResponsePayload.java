package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.item.ArenaBlueprintItem;
import com.rchotwheels.world.ArenaType;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent from client to server ONLY when the player explicitly clicks "Proceed & Build"
 * in the Arena Blueprint confirmation popup.
 */
public record ArenaConfirmResponsePayload(
        BlockPos stakePos,
        int facing2D,
        String arenaTypeId,
        boolean mainHand
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ArenaConfirmResponsePayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("arena_confirm_response"));

    public static final StreamCodec<ByteBuf, ArenaConfirmResponsePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ArenaConfirmResponsePayload::stakePos,
            ByteBufCodecs.VAR_INT, ArenaConfirmResponsePayload::facing2D,
            ByteBufCodecs.STRING_UTF8, ArenaConfirmResponsePayload::arenaTypeId,
            ByteBufCodecs.BOOL, ArenaConfirmResponsePayload::mainHand,
            ArenaConfirmResponsePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(ArenaConfirmResponsePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!(player.level() instanceof ServerLevel serverLevel)) {
                return;
            }
            if (!player.isAlive()) {
                return;
            }

            BlockPos stakePos = payload.stakePos();
            // Ensure player is still near the placement spot
            if (player.distanceToSqr(stakePos.getX() + 0.5, stakePos.getY() + 0.5, stakePos.getZ() + 0.5) > 14.0 * 14.0) {
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.arena_confirm_too_far").withStyle(ChatFormatting.RED),
                        true
                );
                return;
            }

            InteractionHand hand = payload.mainHand() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack held = player.getItemInHand(hand);
            ArenaType requestedType = ArenaType.byId(payload.arenaTypeId());
            if (!(held.getItem() instanceof ArenaBlueprintItem blueprintItem)
                    || blueprintItem.getArenaType() != requestedType) {
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.arena_confirm_missing_item").withStyle(ChatFormatting.RED),
                        true
                );
                return;
            }

            if (!serverLevel.isLoaded(stakePos) || !serverLevel.getBlockState(stakePos).canBeReplaced()) {
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.arena_confirm_blocked").withStyle(ChatFormatting.RED),
                        true
                );
                return;
            }

            Direction facing = Direction.from2DDataValue(payload.facing2D());
            ArenaBlueprintItem.placeArenaSite(serverLevel, player, stakePos, facing, requestedType, held);
        });
    }
}
