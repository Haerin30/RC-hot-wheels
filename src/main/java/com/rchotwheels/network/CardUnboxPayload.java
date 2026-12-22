package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.CardUnboxAnimation;
import com.rchotwheels.entity.CarVariant;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CardUnboxPayload(String variantId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<CardUnboxPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("card_unbox"));

    public static final StreamCodec<ByteBuf, CardUnboxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, CardUnboxPayload::variantId,
            CardUnboxPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(CardUnboxPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CardUnboxAnimation.trigger(CarVariant.byId(payload.variantId())));
    }
}
