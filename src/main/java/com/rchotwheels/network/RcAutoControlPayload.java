package com.rchotwheels.network;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.client.ClientRcAutoControlHandler;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Sent from server to client when an official Race or Military Battle starts or ends,
 * automatically engaging or releasing RC vehicle control and RC Follow Camera!
 */
public record RcAutoControlPayload(
        int vehicleEntityId,
        boolean enableControl,
        boolean enableCamera
) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<RcAutoControlPayload> TYPE =
            new CustomPacketPayload.Type<>(RcHotWheelsMod.id("rc_auto_control"));

    public static final StreamCodec<ByteBuf, RcAutoControlPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RcAutoControlPayload::vehicleEntityId,
            ByteBufCodecs.BOOL, RcAutoControlPayload::enableControl,
            ByteBufCodecs.BOOL, RcAutoControlPayload::enableCamera,
            RcAutoControlPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(RcAutoControlPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientRcAutoControlHandler.handle(payload));
    }
}
