package com.rchotwheels.world;

import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.mixin.ChunkMapAccessor;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks which players are currently viewing the world through an RC Follow-Camera,
 * allowing ChunkMap to stream terrain chunks and entities smoothly around the RC car
 * even across massive arenas hundreds of blocks from the player's standing body!
 */
public final class RcServerCameraManager {
    private static final Map<UUID, UUID> PLAYER_TO_CAMERA_CAR = new ConcurrentHashMap<>();

    private RcServerCameraManager() {}

    public static void setCameraCar(ServerPlayer player, @Nullable RcCarEntity car) {
        if (car == null || car.isRemoved() || car.level() != player.level()) {
            clearCamera(player);
            return;
        }
        PLAYER_TO_CAMERA_CAR.put(player.getUUID(), car.getUUID());
        refreshPlayerTracking(player);
    }

    public static void clearCamera(ServerPlayer player) {
        if (PLAYER_TO_CAMERA_CAR.remove(player.getUUID()) != null) {
            refreshPlayerTracking(player);
        }
    }

    public static boolean isUsingRcCamera(ServerPlayer player) {
        return getActiveCameraCar(player) != null;
    }

    public static @Nullable RcCarEntity getActiveCameraCar(ServerPlayer player) {
        UUID carUuid = PLAYER_TO_CAMERA_CAR.get(player.getUUID());
        if (carUuid == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        Entity entity = serverLevel.getEntity(carUuid);
        if (entity instanceof RcCarEntity car && !car.isRemoved()) {
            return car;
        }
        PLAYER_TO_CAMERA_CAR.remove(player.getUUID());
        return null;
    }

    public static ChunkPos getCameraChunkPos(ServerPlayer player) {
        RcCarEntity car = getActiveCameraCar(player);
        return car != null ? car.chunkPosition() : player.chunkPosition();
    }

    public static Vec3 getCameraPosition(ServerPlayer player) {
        RcCarEntity car = getActiveCameraCar(player);
        return car != null ? car.position() : player.position();
    }

    public static void refreshPlayerTracking(ServerPlayer player) {
        if (player.level() instanceof ServerLevel serverLevel) {
            ChunkMap chunkMap = serverLevel.getChunkSource().chunkMap;
            ((ChunkMapAccessor) chunkMap).rchotwheels$invokeUpdateChunkTracking(player);
            chunkMap.move(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PLAYER_TO_CAMERA_CAR.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        PLAYER_TO_CAMERA_CAR.remove(event.getEntity().getUUID());
    }
}
