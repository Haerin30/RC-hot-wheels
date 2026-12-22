package com.rchotwheels.client;

import com.rchotwheels.network.RcAutoControlPayload;

/**
 * Client-only bridge for server-initiated auto RC control & Follow Camera on event start/end.
 */
public final class ClientRcAutoControlHandler {
    private ClientRcAutoControlHandler() {}

    public static void handle(RcAutoControlPayload payload) {
        RcClientController.applyServerAutoControl(
                payload.vehicleEntityId(),
                payload.enableControl(),
                payload.enableCamera()
        );
    }
}
