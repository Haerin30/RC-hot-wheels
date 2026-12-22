package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.item.RcControllerItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record RcRecallPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RcRecallPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("rc_recall"));

    public static final StreamCodec<ByteBuf, RcRecallPayload> STREAM_CODEC =
            StreamCodec.unit(new RcRecallPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RcRecallPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ItemStack controller = getHeldController(player);
            if (controller.isEmpty()) {
                return;
            }
            UUID linked = RcControllerItem.getLinkedCarUuid(controller);
            if (linked == null) {
                return;
            }
            if (!(player.level() instanceof ServerLevel serverLevel)) {
                return;
            }

            Entity entity = serverLevel.getEntity(linked);
            if (entity instanceof RcCarEntity car && !car.isRemoved()) {
                car.recallToPlayer(player);
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.recalled").withStyle(ChatFormatting.AQUA),
                        true
                );
            } else if (entity instanceof RcMilitaryEntity mil && !mil.isRemoved()) {
                mil.recallToPlayer(player);
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.recalled").withStyle(ChatFormatting.AQUA),
                        true
                );
            } else {
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.recall_missing").withStyle(ChatFormatting.RED),
                        true
                );
            }
        });
    }

    private static ItemStack getHeldController(ServerPlayer player) {
        if (player.getMainHandItem().getItem() instanceof RcControllerItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof RcControllerItem) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }
}
