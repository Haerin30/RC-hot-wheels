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
        registrar.playToServer(
                RcCameraModePayload.TYPE,
                RcCameraModePayload.STREAM_CODEC,
                RcCameraModePayload::handleServer
        );
        registrar.playToClient(
                CardUnboxPayload.TYPE,
                CardUnboxPayload.STREAM_CODEC,
                CardUnboxPayload::handleClient
        );
        registrar.playToClient(
                RaceHudPayload.TYPE,
                RaceHudPayload.STREAM_CODEC,
                RaceHudPayload::handleClient
        );
        registrar.playToClient(
                ArenaConfirmOpenPayload.TYPE,
                ArenaConfirmOpenPayload.STREAM_CODEC,
                ArenaConfirmOpenPayload::handleClient
        );
        registrar.playToServer(
                ArenaConfirmResponsePayload.TYPE,
                ArenaConfirmResponsePayload.STREAM_CODEC,
                ArenaConfirmResponsePayload::handleServer
        );
        registrar.playToClient(
                RaceLobbySyncPayload.TYPE,
                RaceLobbySyncPayload.STREAM_CODEC,
                RaceLobbySyncPayload::handleClient
        );
        registrar.playToServer(
                RaceLobbyActionPayload.TYPE,
                RaceLobbyActionPayload.STREAM_CODEC,
                RaceLobbyActionPayload::handleServer
        );
        registrar.playToClient(
                BattleLobbySyncPayload.TYPE,
                BattleLobbySyncPayload.STREAM_CODEC,
                BattleLobbySyncPayload::handleClient
        );
        registrar.playToServer(
                BattleLobbyActionPayload.TYPE,
                BattleLobbyActionPayload.STREAM_CODEC,
                BattleLobbyActionPayload::handleServer
        );
        registrar.playToClient(
                BattleHudPayload.TYPE,
                BattleHudPayload.STREAM_CODEC,
                BattleHudPayload::handleClient
        );
        registrar.playToClient(
                RcAutoControlPayload.TYPE,
                RcAutoControlPayload.STREAM_CODEC,
                RcAutoControlPayload::handleClient
        );
    }
}
