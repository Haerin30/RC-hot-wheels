package com.rchotwheels.world;

import com.rchotwheels.RcHotWheelsMod;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

public final class ModChunkTickets {
    public static final TicketController RC_CAR_TICKET_CONTROLLER =
            new TicketController(RcHotWheelsMod.id("rc_car_chunks"));

    private ModChunkTickets() {}

    public static void registerTicketControllers(RegisterTicketControllersEvent event) {
        event.register(RC_CAR_TICKET_CONTROLLER);
    }
}
