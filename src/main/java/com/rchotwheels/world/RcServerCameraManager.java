package com.rchotwheels.world;

import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.mixin.ChunkMapAccessor;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are viewing the world through an RC Follow-Camera so:
 * 1. ChunkMap streams terrain & entities around the distant RC car across huge arenas.
 * 2. The player's standing body is safely anchored (no gravity/fall damage) while the client's
 *    chunk cache is shifted away, and held briefly on exit until their standing chunk reloads!
 */
public final class RcServerCameraManager {
    private static final class CameraSession {
        final UUID carUuid;
        final Vec3 anchorPos;
        final boolean prevNoGravity;
        boolean ending = false;
        int exitGraceTicks = 0;

        CameraSession(UUID carUuid, Vec3 anchorPos, boolean prevNoGravity) {
            this.carUuid = carUuid;
            this.anchorPos = anchorPos;
            this.prevNoGravity = prevNoGravity;
        }
    }

    private static final Map<UUID, CameraSession> SESSIONS = new ConcurrentHashMap<>();

    private RcServerCameraManager() {}

    public static void setCameraCar(ServerPlayer player, @Nullable RcCarEntity car) {
        setCameraEntity(player, car);
    }

    public static void setCameraEntity(ServerPlayer player, @Nullable Entity vehicle) {
        if (vehicle == null || vehicle.isRemoved() || vehicle.level() != player.level()) {
            clearCamera(player);
            return;
        }
        CameraSession existing = SESSIONS.get(player.getUUID());
        Vec3 anchor = existing != null ? existing.anchorPos : player.position();
        boolean prevNoGrav = existing != null ? existing.prevNoGravity : player.isNoGravity();

        SESSIONS.put(player.getUUID(), new CameraSession(vehicle.getUUID(), anchor, prevNoGrav));
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        refreshPlayerTracking(player);
    }

    public static void clearCamera(ServerPlayer player) {
        CameraSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        if (!session.ending) {
            session.ending = true;
            session.exitGraceTicks = 20; // Keep player safely anchored ~1s while client reloads floor chunks
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.teleportTo(session.anchorPos.x, session.anchorPos.y, session.anchorPos.z);
            refreshPlayerTracking(player);
        }
    }

    public static boolean isUsingRcCamera(ServerPlayer player) {
        return getActiveCameraEntity(player) != null;
    }

    public static @Nullable RcCarEntity getActiveCameraCar(ServerPlayer player) {
        Entity e = getActiveCameraEntity(player);
        return (e instanceof RcCarEntity car) ? car : null;
    }

    public static @Nullable Entity getActiveCameraEntity(ServerPlayer player) {
        CameraSession session = SESSIONS.get(player.getUUID());
        if (session == null || session.ending || !(player.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        Entity entity = serverLevel.getEntity(session.carUuid);
        if ((entity instanceof RcCarEntity || entity instanceof RcMilitaryEntity) && !entity.isRemoved()) {
            return entity;
        }
        clearCamera(player);
        return null;
    }

    public static ChunkPos getCameraChunkPos(ServerPlayer player) {
        Entity v = getActiveCameraEntity(player);
        return v != null ? v.chunkPosition() : player.chunkPosition();
    }

    public static Vec3 getCameraPosition(ServerPlayer player) {
        Entity v = getActiveCameraEntity(player);
        return v != null ? v.position() : player.position();
    }

    public static void refreshPlayerTracking(ServerPlayer player) {
        if (player.level() instanceof ServerLevel serverLevel) {
            ChunkMap chunkMap = serverLevel.getChunkSource().chunkMap;
            ((ChunkMapAccessor) chunkMap).rchotwheels$invokeUpdateChunkTracking(player);
            chunkMap.move(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CameraSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }

        // Keep standing body pinned safely at anchor so unloaded client floor chunks can never pull player down
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        if (player.position().distanceToSqr(session.anchorPos) > 0.01) {
            player.setPos(session.anchorPos.x, session.anchorPos.y, session.anchorPos.z);
        }

        if (session.ending) {
            session.exitGraceTicks--;
            if (session.exitGraceTicks <= 0) {
                SESSIONS.remove(player.getUUID());
                player.setNoGravity(session.prevNoGravity);
                player.setDeltaMovement(Vec3.ZERO);
                player.fallDistance = 0.0F;
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        CameraSession session = SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.fallDistance = 0.0F;
        if (player.position().distanceToSqr(session.anchorPos) > 0.01) {
            player.setPos(session.anchorPos.x, session.anchorPos.y, session.anchorPos.z);
        }
    }

    @SubscribeEvent
    public static void onPlayerDamaged(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && SESSIONS.containsKey(player.getUUID())) {
            clearCamera(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CameraSession session = SESSIONS.remove(event.getEntity().getUUID());
        if (session != null) {
            event.getEntity().setNoGravity(session.prevNoGravity);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        CameraSession session = SESSIONS.remove(event.getEntity().getUUID());
        if (session != null) {
            event.getEntity().setNoGravity(session.prevNoGravity);
        }
    }
}
