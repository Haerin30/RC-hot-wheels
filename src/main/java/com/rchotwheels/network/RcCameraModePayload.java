package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.world.RcServerCameraManager;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RcCameraModePayload(boolean enabled, int carEntityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<RcCameraModePayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("rc_camera_mode"));

    public static final StreamCodec<ByteBuf, RcCameraModePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, RcCameraModePayload::enabled,
            ByteBufCodecs.VAR_INT, RcCameraModePayload::carEntityId,
            RcCameraModePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RcCameraModePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!payload.enabled()) {
                RcServerCameraManager.clearCamera(player);
                return;
            }
            Entity entity = player.level().getEntity(payload.carEntityId());
            if ((entity instanceof RcCarEntity || entity instanceof RcMilitaryEntity) && !entity.isRemoved()) {
                RcServerCameraManager.setCameraEntity(player, entity);
            } else {
                RcServerCameraManager.clearCamera(player);
            }
        });
    }
}
