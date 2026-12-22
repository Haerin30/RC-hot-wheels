package com.rchotwheels.client;

import com.rchotwheels.entity.RcCarEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * Manages smooth continuous looping 3D audio (Engine RPM, Tire Drift Screech, Nitro Boost)
 * for all nearby active RC Hot Wheels cars relative to the current camera entity!
 */
public final class RcSoundManager {
    private static final double START_AUDIBLE_DIST_SQR = 42.0 * 42.0;

    private static final Map<Integer, RcEngineSoundInstance> ENGINE_SOUNDS = new HashMap<>();
    private static final Map<Integer, RcDriftSoundInstance> DRIFT_SOUNDS = new HashMap<>();
    private static final Map<Integer, RcBoostSoundInstance> BOOST_SOUNDS = new HashMap<>();

    private RcSoundManager() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }

        // Prune finished sound instances
        ENGINE_SOUNDS.values().removeIf(RcEngineSoundInstance::isStopped);
        DRIFT_SOUNDS.values().removeIf(RcDriftSoundInstance::isStopped);
        BOOST_SOUNDS.values().removeIf(RcBoostSoundInstance::isStopped);

        Entity listener = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        RcCarEntity activeCar = RcClientController.getActiveCar();

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof RcCarEntity car) || car.isRemoved()) {
                continue;
            }
            if (car.distanceToSqr(listener) > START_AUDIBLE_DIST_SQR) {
                continue;
            }

            int id = car.getId();
            boolean isActive = (car == activeCar);
            boolean moving = Math.abs(car.getSyncedSpeed()) > 0.03F;

            // 1. Engine RPM loop (always active while controlled, or for any nearby moving RC car!)
            if ((isActive || moving) && !ENGINE_SOUNDS.containsKey(id)) {
                RcEngineSoundInstance sound = new RcEngineSoundInstance(car);
                ENGINE_SOUNDS.put(id, sound);
                mc.getSoundManager().play(sound);
            }

            // 2. Tire drift screech loop
            if (car.isDrifting() && Math.abs(car.getSyncedSpeed()) > 0.14F && !DRIFT_SOUNDS.containsKey(id)) {
                RcDriftSoundInstance sound = new RcDriftSoundInstance(car);
                DRIFT_SOUNDS.put(id, sound);
                mc.getSoundManager().play(sound);
            }

            // 3. Nitro / Turbo boost jet loop
            if (car.isBoosting() && !BOOST_SOUNDS.containsKey(id)) {
                RcBoostSoundInstance sound = new RcBoostSoundInstance(car);
                BOOST_SOUNDS.put(id, sound);
                mc.getSoundManager().play(sound);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ENGINE_SOUNDS.clear();
        DRIFT_SOUNDS.clear();
        BOOST_SOUNDS.clear();
    }
}
