package com.rchotwheels.client;

import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.network.RcCameraModePayload;
import com.rchotwheels.network.RcInputPayload;
import com.rchotwheels.network.RcRecallPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Manages client-side RC driving, independent mouse turret aiming for Tanks/SPAAs,
 * explicit Right-Click activation (holding the controller alone does NOT start driving!),
 * and automatic RC Control + Follow Camera when an official Race or Battle starts!
 */
public final class RcClientController {
    private static @Nullable RcCarEntity activeCar = null;
    private static @Nullable RcMilitaryEntity activeMilitary = null;
    private static int lastControlledEntityId = -1;

    // Explicit activation flag: holding the controller alone keeps walking normal until Right-Clicked (or Event starts)!
    private static boolean rcControlActive = false;
    private static int eventControlledEntityId = -1;
    private static boolean pendingAutoCamera = false;

    private static float pendingThrottle = 0.0F;
    private static float pendingSteer = 0.0F;
    private static boolean pendingDrifting = false;
    private static boolean pendingBoosting = false;
    private static boolean hasPendingInput = false;

    private static boolean rcCameraEnabled = false;
    private static @Nullable Vec3 clientAnchorPos = null;
    private static int exitFloorWaitTicks = 0;
    private static CameraType savedCameraType = CameraType.FIRST_PERSON;
    private static float smoothCamYaw = 0.0F;
    private static float smoothCamDistance = 2.4F;
    private static float smoothBoostFov = 0.0F;
    private static boolean cameraYawInitialized = false;
    private static long lastCamFrameNanos = 0L;
    private static long lastDistFrameNanos = 0L;
    private static long lastFovFrameNanos = 0L;

    private RcClientController() {}

    public static @Nullable RcCarEntity getActiveCar() {
        return rcControlActive ? activeCar : null;
    }

    public static @Nullable RcMilitaryEntity getActiveMilitary() {
        return rcControlActive ? activeMilitary : null;
    }

    public static @Nullable Entity getActiveVehicle() {
        if (!rcControlActive) return null;
        return activeCar != null ? activeCar : activeMilitary;
    }

    public static boolean isControlActive() {
        return rcControlActive && (activeCar != null || activeMilitary != null);
    }

    public static boolean isHoldingPairedStandbyController() {
        Minecraft mc = Minecraft.getInstance();
        if (rcControlActive || mc.player == null || mc.level == null) {
            return false;
        }
        ItemStack controller = getHeldController(mc.player);
        return !controller.isEmpty() && findClientLinkedVehicle(mc.level, controller) != null;
    }

    public static boolean isRcCameraEnabled() {
        return rcCameraEnabled && getActiveVehicle() != null;
    }

    /**
     * Called when the server starts or ends an official Race or Military Battle event.
     */
    public static void applyServerAutoControl(int vehicleEntityId, boolean enableControl, boolean enableCamera) {
        Minecraft mc = Minecraft.getInstance();
        if (!enableControl || vehicleEntityId < 0) {
            eventControlledEntityId = -1;
            pendingAutoCamera = false;
            stopControl(mc, false);
            return;
        }

        eventControlledEntityId = vehicleEntityId;
        pendingAutoCamera = enableCamera;
        if (mc.level != null) {
            Entity ent = mc.level.getEntity(vehicleEntityId);
            if (ent instanceof RcCarEntity || ent instanceof RcMilitaryEntity) {
                engageControlOn(mc, ent, enableCamera, false);
                pendingAutoCamera = false;
            }
        }
    }

    private static void engageControlOn(Minecraft mc, Entity veh, boolean enableCamera, boolean notify) {
        if (veh instanceof RcCarEntity car) {
            activeCar = car;
            activeMilitary = null;
        } else if (veh instanceof RcMilitaryEntity mil) {
            activeCar = null;
            activeMilitary = mil;
            // Sync mouse yaw once to the tank's current turret heading so aiming starts smoothly!
            if (mc.player != null) {
                mc.player.setYRot(mil.getTurretYaw());
                mc.player.yRotO = mil.getTurretYaw();
            }
        } else {
            return;
        }

        rcControlActive = true;
        if (enableCamera) {
            setRcCamera(mc, true, false);
        }
        if (notify && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.55F, 1.35F);
            String key = (veh instanceof RcMilitaryEntity)
                    ? "message.rchotwheels.control_on_military"
                    : "message.rchotwheels.control_on";
            mc.player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GREEN), true);
        }
    }

    private static void stopControl(Minecraft mc, boolean notify) {
        if (lastControlledEntityId != -1 && mc.getConnection() != null) {
            float yaw = mc.player != null ? mc.player.getYRot() : 0.0F;
            PacketDistributor.sendToServer(new RcInputPayload(lastControlledEntityId, 0.0F, 0.0F, false, false, yaw));
            lastControlledEntityId = -1;
        }
        boolean wasActive = rcControlActive;
        rcControlActive = false;
        activeCar = null;
        activeMilitary = null;
        hasPendingInput = false;
        if (rcCameraEnabled || mc.getCameraEntity() instanceof RcCarEntity || mc.getCameraEntity() instanceof RcMilitaryEntity) {
            setRcCamera(mc, false, false);
        }
        if (notify && wasActive && mc.player != null) {
            mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.45F, 0.85F);
            mc.player.displayClientMessage(
                    Component.translatable("message.rchotwheels.control_off").withStyle(ChatFormatting.GRAY),
                    true
            );
        }
    }

    private static ItemStack getHeldController(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof RcControllerItem) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof RcControllerItem) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    private static void setRcCamera(Minecraft mc, boolean enable, boolean notify) {
        if (mc.player == null) {
            rcCameraEnabled = false;
            return;
        }
        Entity activeVeh = getActiveVehicle();
        if (enable && activeVeh != null && !activeVeh.isRemoved()) {
            if (!rcCameraEnabled) {
                savedCameraType = mc.options.getCameraType();
                clientAnchorPos = mc.player.position();
                exitFloorWaitTicks = 0;
                smoothCamYaw = activeVeh.getYRot();
                smoothCamDistance = (activeVeh instanceof RcMilitaryEntity) ? 3.0F : 2.4F;
                smoothBoostFov = 0.0F;
                cameraYawInitialized = true;
                long now = System.nanoTime();
                lastCamFrameNanos = now;
                lastDistFrameNanos = now;
                lastFovFrameNanos = now;
                if (activeVeh instanceof RcMilitaryEntity mil) {
                    mc.player.setYRot(mil.getTurretYaw());
                    mc.player.yRotO = mil.getTurretYaw();
                }
            }
            rcCameraEnabled = true;
            mc.setCameraEntity(activeVeh);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            PacketDistributor.sendToServer(new RcCameraModePayload(true, activeVeh.getId()));
            if (notify) {
                mc.player.displayClientMessage(
                        Component.translatable("message.rchotwheels.camera_on").withStyle(ChatFormatting.AQUA),
                        true
                );
            }
        } else {
            if (rcCameraEnabled || mc.getCameraEntity() instanceof RcCarEntity || mc.getCameraEntity() instanceof RcMilitaryEntity) {
                rcCameraEnabled = false;
                cameraYawInitialized = false;
                exitFloorWaitTicks = 25;
                mc.setCameraEntity(mc.player);
                mc.options.setCameraType(savedCameraType);
                if (mc.getConnection() != null) {
                    PacketDistributor.sendToServer(new RcCameraModePayload(false, -1));
                }
                if (notify) {
                    mc.player.displayClientMessage(
                            Component.translatable("message.rchotwheels.camera_off").withStyle(ChatFormatting.GRAY),
                            true
                    );
                }
            } else {
                rcCameraEnabled = false;
            }
        }
    }

    private static @Nullable Entity findClientLinkedVehicle(ClientLevel level, ItemStack controller) {
        UUID linked = RcControllerItem.getLinkedCarUuid(controller);
        if (linked == null) {
            return null;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if ((entity instanceof RcCarEntity || entity instanceof RcMilitaryEntity)
                    && !entity.isRemoved() && linked.equals(entity.getUUID())) {
                return entity;
            }
        }
        return null;
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!event.getLevel().isClientSide()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player || player.isShiftKeyDown() || !(mc.level instanceof ClientLevel clientLevel)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof RcControllerItem)) {
            return;
        }

        // During an active event, Right-Click toggles Follow Camera rather than dropping control mid-race/battle
        if (eventControlledEntityId != -1 && rcControlActive) {
            setRcCamera(mc, !rcCameraEnabled, true);
            return;
        }

        Entity linked = findClientLinkedVehicle(clientLevel, stack);
        if (linked == null) {
            return;
        }

        // Using (Right-Clicking) the paired controller starts/stops RC Control!
        if (rcControlActive) {
            stopControl(mc, true);
        } else {
            engageControlOn(mc, linked, false, true);
        }
    }

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player || mc.level == null || mc.screen != null) {
            return;
        }

        // Only capture WASD when RC Control has been explicitly activated (via Right-Click or Event Auto-Start)!
        Entity veh = getActiveVehicle();
        if (veh == null || veh.isRemoved()) {
            return;
        }

        Input input = event.getInput();

        pendingThrottle = input.forwardImpulse;
        pendingSteer = -input.leftImpulse; // D (-1 leftImpulse) -> +1 steer (turn right)
        pendingDrifting = input.jumping || (veh instanceof RcMilitaryEntity && mc.options.keyAttack.isDown());
        pendingBoosting = input.shiftKeyDown || mc.options.keySprint.isDown();
        hasPendingInput = true;

        // Freeze player walking while actively controlling the RC vehicle
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            resetState();
            return;
        }

        ItemStack controller = getHeldController(mc.player);

        // Allow recalling paired RC vehicle with [R] whenever holding a paired controller!
        if (!controller.isEmpty() && RcControllerItem.getLinkedCarUuid(controller) != null && mc.screen == null) {
            while (ModKeyMappings.RECALL_RC_CAR.consumeClick()) {
                PacketDistributor.sendToServer(new RcRecallPayload());
            }
        } else {
            while (ModKeyMappings.RECALL_RC_CAR.consumeClick()) {
                // Drain clicks
            }
        }

        // Complete pending event auto-control once the entity is synced on the client
        if (eventControlledEntityId != -1) {
            Entity eventVeh = mc.level.getEntity(eventControlledEntityId);
            if ((eventVeh instanceof RcCarEntity || eventVeh instanceof RcMilitaryEntity) && !eventVeh.isRemoved()) {
                if (!rcControlActive || getActiveVehicle() != eventVeh) {
                    engageControlOn(mc, eventVeh, pendingAutoCamera, false);
                    pendingAutoCamera = false;
                }
            } else if (rcControlActive) {
                stopControl(mc, false);
            }
        }

        // If NOT in an event, losing the held paired controller automatically deactivates RC control!
        if (eventControlledEntityId == -1 && rcControlActive) {
            Entity linked = controller.isEmpty() ? null : findClientLinkedVehicle(mc.level, controller);
            if (linked == null || linked.isRemoved() || mc.player.isDeadOrDying()) {
                stopControl(mc, false);
                return;
            }
            if (linked != getActiveVehicle()) {
                engageControlOn(mc, linked, rcCameraEnabled, false);
            }
        }

        Entity controlled = getActiveVehicle();
        if (controlled == null || controlled.isRemoved() || mc.player.isDeadOrDying()) {
            while (ModKeyMappings.TOGGLE_RC_CAMERA.consumeClick()) {
                // Drain camera key clicks when not actively controlling
            }
            if (rcControlActive) {
                stopControl(mc, false);
            }
            return;
        }

        // Handle toggle camera keybind (V) while actively controlling
        while (ModKeyMappings.TOGGLE_RC_CAMERA.consumeClick()) {
            setRcCamera(mc, !rcCameraEnabled, true);
        }

        // Keep chase camera locked if user switched camera perspective externally
        if (rcCameraEnabled) {
            if (mc.getCameraEntity() != controlled) {
                mc.setCameraEntity(controlled);
            }
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        }

        // Send control & independent turret yaw packet to server
        float turretAimYaw = mc.player.getYRot();
        boolean isMilitary = controlled instanceof RcMilitaryEntity;
        if (mc.screen == null && (hasPendingInput || isMilitary)) {
            PacketDistributor.sendToServer(new RcInputPayload(
                    controlled.getId(),
                    hasPendingInput ? pendingThrottle : 0.0F,
                    hasPendingInput ? pendingSteer : 0.0F,
                    hasPendingInput && pendingDrifting,
                    hasPendingInput && pendingBoosting,
                    turretAimYaw
            ));
            lastControlledEntityId = controlled.getId();
            hasPendingInput = false;
        } else if (mc.screen != null && lastControlledEntityId != -1) {
            PacketDistributor.sendToServer(new RcInputPayload(lastControlledEntityId, 0.0F, 0.0F, false, false, turretAimYaw));
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        Entity camEnt = mc.getCameraEntity();
        if (!rcCameraEnabled || mc.player == null || !(camEnt instanceof RcCarEntity || camEnt instanceof RcMilitaryEntity)) {
            return;
        }

        float partialTick = (float) event.getPartialTick();

        if (camEnt instanceof RcMilitaryEntity) {
            // Free 360° mouse-driven orbit camera synced with turret aim!
            float aimYaw = Mth.rotLerp(partialTick, mc.player.yRotO, mc.player.getYRot());
            float aimPitch = Mth.lerp(partialTick, mc.player.xRotO, mc.player.getXRot());
            event.setYaw(aimYaw);
            event.setPitch(Mth.clamp(16.0F + aimPitch * 0.45F, 5.0F, 42.0F));
            event.setRoll(0.0F);
            return;
        }

        // RC Car smooth drift-following chase camera
        RcCarEntity car = (RcCarEntity) camEnt;
        float targetYaw = Mth.rotLerp(partialTick, car.yRotO, car.getYRot());

        long now = System.nanoTime();
        float dt = lastCamFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastCamFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
        lastCamFrameNanos = now;

        if (!cameraYawInitialized) {
            smoothCamYaw = targetYaw;
            cameraYawInitialized = true;
        } else {
            float alpha = 1.0F - (float) Math.exp(-8.5 * dt);
            float delta = Mth.wrapDegrees(targetYaw - smoothCamYaw);
            smoothCamYaw = Mth.wrapDegrees(smoothCamYaw + delta * alpha);
        }

        float carPitch = Mth.lerp(partialTick, car.xRotO, car.getXRot());
        float driftAngle = Mth.lerp(partialTick, car.prevDriftAngle, car.getSyncedDriftAngle());

        event.setYaw(smoothCamYaw);
        event.setPitch(16.0F + Mth.clamp(carPitch * 0.25F, -8.0F, 8.0F));
        event.setRoll(Mth.clamp(-driftAngle * 0.08F, -2.5F, 2.5F));
    }

    @SubscribeEvent
    public static void onDetachedCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Entity camEnt = mc.getCameraEntity();
        if (!rcCameraEnabled || !(camEnt instanceof RcCarEntity || camEnt instanceof RcMilitaryEntity)) {
            return;
        }
        long now = System.nanoTime();
        float dt = lastDistFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastDistFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
        lastDistFrameNanos = now;

        boolean boosting = (camEnt instanceof RcCarEntity c && c.isBoosting()) || (camEnt instanceof RcMilitaryEntity m && m.isBoosting());
        float baseDist = (camEnt instanceof RcMilitaryEntity) ? 3.15F : 2.35F;
        float targetDist = boosting ? (baseDist + 0.45F) : baseDist;
        float alpha = 1.0F - (float) Math.exp(-6.0 * dt);
        smoothCamDistance = Mth.lerp(alpha, smoothCamDistance, targetDist);
        event.setDistance(smoothCamDistance);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!rcCameraEnabled || !(mc.getCameraEntity() instanceof RcCarEntity car)) {
            return;
        }
        long now = System.nanoTime();
        float dt = lastFovFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastFovFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
        lastFovFrameNanos = now;

        float targetExtra = car.isBoosting() ? 11.0F : (Math.abs(car.getSyncedSpeed()) / RcCarEntity.MAX_NORMAL_SPEED) * 3.5F;
        float alpha = 1.0F - (float) Math.exp(-7.5 * dt);
        smoothBoostFov = Mth.lerp(alpha, smoothBoostFov, targetExtra);
        event.setFOV(event.getFOV() + smoothBoostFov);
    }

    @SubscribeEvent
    public static void onLocalPlayerTickPre(PlayerTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player || !player.level().isClientSide || clientAnchorPos == null) {
            return;
        }
        if (rcCameraEnabled || exitFloorWaitTicks > 0) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.setPos(clientAnchorPos.x, clientAnchorPos.y, clientAnchorPos.z);
        }
    }

    @SubscribeEvent
    public static void onLocalPlayerTickPost(PlayerTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player || !player.level().isClientSide || clientAnchorPos == null) {
            return;
        }
        if (rcCameraEnabled) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.setPos(clientAnchorPos.x, clientAnchorPos.y, clientAnchorPos.z);
        } else if (exitFloorWaitTicks > 0) {
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            player.setPos(clientAnchorPos.x, clientAnchorPos.y, clientAnchorPos.z);
            exitFloorWaitTicks--;

            int chunkX = SectionPos.blockToSectionCoord(clientAnchorPos.x);
            int chunkZ = SectionPos.blockToSectionCoord(clientAnchorPos.z);
            boolean floorChunkReady = mc.level != null && mc.level.getChunkSource().hasChunk(chunkX, chunkZ);
            if ((floorChunkReady && exitFloorWaitTicks <= 20) || exitFloorWaitTicks <= 0) {
                exitFloorWaitTicks = 0;
                clientAnchorPos = null;
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        resetState();
    }

    private static void resetState() {
        activeCar = null;
        activeMilitary = null;
        lastControlledEntityId = -1;
        rcControlActive = false;
        eventControlledEntityId = -1;
        pendingAutoCamera = false;
        rcCameraEnabled = false;
        clientAnchorPos = null;
        exitFloorWaitTicks = 0;
        cameraYawInitialized = false;
        hasPendingInput = false;
        CardUnboxAnimation.clear();
        ClientRaceHudState.clear();
        ClientBattleHudState.clear();
    }
}
