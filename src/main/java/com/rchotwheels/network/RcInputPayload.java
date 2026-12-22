package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.item.RcControllerItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record RcInputPayload(
        int carEntityId,
        float throttle,
        float steer,
        boolean drifting,
        boolean boosting
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<RcInputPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("rc_input"));

    public static final StreamCodec<ByteBuf, RcInputPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RcInputPayload::carEntityId,
            ByteBufCodecs.FLOAT, RcInputPayload::throttle,
            ByteBufCodecs.FLOAT, RcInputPayload::steer,
            ByteBufCodecs.BOOL, RcInputPayload::drifting,
            ByteBufCodecs.BOOL, RcInputPayload::boosting,
            RcInputPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleServer(RcInputPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            Entity target = player.level().getEntity(payload.carEntityId());
            if (target instanceof RcCarEntity car && !car.isRemoved()) {
                if (car.distanceToSqr(player) > RcCarEntity.MAX_CONTROL_RANGE * RcCarEntity.MAX_CONTROL_RANGE) {
                    car.clearDriverInput();
                    return;
                }
                boolean isZeroInput = payload.throttle() == 0.0F
                        && payload.steer() == 0.0F
                        && !payload.drifting()
                        && !payload.boosting();
                if (isZeroInput) {
                    car.clearDriverInput();
                    return;
                }
                if (isHoldingPairedController(player, car.getUUID())) {
                    car.applyDriverInput(player, payload.throttle(), payload.steer(), payload.drifting(), payload.boosting());
                }
            } else if (target instanceof RcMilitaryEntity mil && !mil.isRemoved()) {
                if (mil.distanceToSqr(player) > RcMilitaryEntity.MAX_CONTROL_RANGE * RcMilitaryEntity.MAX_CONTROL_RANGE) {
                    mil.clearDriverInput();
                    return;
                }
                boolean isZeroInput = payload.throttle() == 0.0F
                        && payload.steer() == 0.0F
                        && !payload.drifting()
                        && !payload.boosting();
                if (isZeroInput) {
                    mil.clearDriverInput();
                    return;
                }
                if (isHoldingPairedController(player, mil.getUUID())) {
                    // For RC Military vehicles, Space (drifting slot) = FIRE WEAPON!
                    mil.applyDriverInput(player, payload.throttle(), payload.steer(), payload.drifting(), payload.boosting());
                }
            }
        });
    }

    private static boolean isHoldingPairedController(ServerPlayer player, UUID carUuid) {
        return matchesController(player.getMainHandItem(), carUuid)
                || matchesController(player.getOffhandItem(), carUuid);
    }

    private static boolean matchesController(ItemStack stack, UUID carUuid) {
        if (!(stack.getItem() instanceof RcControllerItem)) {
            return false;
        }
        UUID linked = RcControllerItem.getLinkedCarUuid(stack);
        return carUuid.equals(linked);
    }
}
