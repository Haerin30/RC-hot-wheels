package com.rchotwheels.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                RcInputPayload.TYPE,
                RcInputPayload.STREAM_CODEC,
                RcInputPayload::handleServer
        );
        registrar.playToServer(
                RcRecallPayload.TYPE,
                RcRecallPayload.STREAM_CODEC,
                RcRecallPayload::handleServer
        );
        registrar.playToClient(
                CardUnboxPayload.TYPE,
                CardUnboxPayload.STREAM_CODEC,
                CardUnboxPayload::handleClient
        );
    }
}
