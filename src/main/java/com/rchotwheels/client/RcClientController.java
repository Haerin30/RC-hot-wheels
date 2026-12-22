package com.rchotwheels.client;

import com.rchotwheels.entity.RcCarEntity;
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

public final class RcClientController {
    private static @Nullable RcCarEntity activeCar = null;
    private static int lastControlledEntityId = -1;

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
        return activeCar;
    }

    public static boolean isRcCameraEnabled() {
        return rcCameraEnabled && activeCar != null;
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
        if (enable && activeCar != null && !activeCar.isRemoved()) {
            if (!rcCameraEnabled) {
                savedCameraType = mc.options.getCameraType();
                clientAnchorPos = mc.player.position();
                exitFloorWaitTicks = 0;
                smoothCamYaw = activeCar.getYRot();
                smoothCamDistance = 2.4F;
                smoothBoostFov = 0.0F;
                cameraYawInitialized = true;
                long now = System.nanoTime();
                lastCamFrameNanos = now;
                lastDistFrameNanos = now;
                lastFovFrameNanos = now;
            }
            rcCameraEnabled = true;
            mc.setCameraEntity(activeCar);
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            PacketDistributor.sendToServer(new RcCameraModePayload(true, activeCar.getId()));
            if (notify) {
                mc.player.displayClientMessage(
                        Component.translatable("message.rchotwheels.camera_on").withStyle(ChatFormatting.AQUA),
                        true
                );
            }
        } else {
            if (rcCameraEnabled || mc.getCameraEntity() instanceof RcCarEntity) {
                rcCameraEnabled = false;
                cameraYawInitialized = false;
                exitFloorWaitTicks = 25; // Keep local player safely frozen until standing floor chunk finishes streaming back!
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

    private static @Nullable RcCarEntity findClientLinkedCar(ClientLevel level, ItemStack controller) {
        UUID linked = RcControllerItem.getLinkedCarUuid(controller);
        if (linked == null) {
            return null;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof RcCarEntity car && !car.isRemoved() && linked.equals(car.getUUID())) {
                return car;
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
        RcCarEntity linked = findClientLinkedCar(clientLevel, stack);
        if (linked != null) {
            activeCar = linked;
            setRcCamera(mc, !rcCameraEnabled, true);
        }
    }

    @SubscribeEvent
    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = event.getEntity();
        if (player != mc.player || mc.level == null || mc.screen != null) {
            return;
        }

        ItemStack controller = getHeldController(player);
        if (controller.isEmpty()) {
            return;
        }
        RcCarEntity car = findClientLinkedCar(mc.level, controller);
        if (car == null) {
            return;
        }

        activeCar = car;
        Input input = event.getInput();

        pendingThrottle = input.forwardImpulse;
        pendingSteer = -input.leftImpulse; // D (-1 leftImpulse) -> +1 steer (turn right)
        pendingDrifting = input.jumping;
        pendingBoosting = input.shiftKeyDown || mc.options.keySprint.isDown();
        hasPendingInput = true;

        // Freeze player movement while actively operating the RC controller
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

        // Allow recalling paired RC car with [R] even if it's currently far away!
        if (!controller.isEmpty() && RcControllerItem.getLinkedCarUuid(controller) != null && mc.screen == null) {
            while (ModKeyMappings.RECALL_RC_CAR.consumeClick()) {
                PacketDistributor.sendToServer(new RcRecallPayload());
            }
        } else {
            while (ModKeyMappings.RECALL_RC_CAR.consumeClick()) {
                // Drain clicks when not holding a paired controller
            }
        }

        RcCarEntity linked = controller.isEmpty() ? null : findClientLinkedCar(mc.level, controller);

        if (linked == null || linked.isRemoved() || mc.player.isDeadOrDying()) {
            if (lastControlledEntityId != -1) {
                PacketDistributor.sendToServer(new RcInputPayload(lastControlledEntityId, 0.0F, 0.0F, false, false));
                lastControlledEntityId = -1;
            }
            activeCar = null;
            hasPendingInput = false;
            if (rcCameraEnabled || mc.getCameraEntity() instanceof RcCarEntity) {
                setRcCamera(mc, false, false);
            }
            return;
        }

        activeCar = linked;

        // Handle toggle camera keybind (V)
        while (ModKeyMappings.TOGGLE_RC_CAMERA.consumeClick()) {
            setRcCamera(mc, !rcCameraEnabled, true);
        }

        // Keep chase camera locked if user switched camera perspective externally
        if (rcCameraEnabled) {
            if (mc.getCameraEntity() != activeCar) {
                mc.setCameraEntity(activeCar);
            }
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        }

        // Send control packet to server
        if (mc.screen == null && hasPendingInput) {
            PacketDistributor.sendToServer(new RcInputPayload(
                    activeCar.getId(),
                    pendingThrottle,
                    pendingSteer,
                    pendingDrifting,
                    pendingBoosting
            ));
            lastControlledEntityId = activeCar.getId();
            hasPendingInput = false;
        } else if (mc.screen != null && lastControlledEntityId != -1) {
            PacketDistributor.sendToServer(new RcInputPayload(lastControlledEntityId, 0.0F, 0.0F, false, false));
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (!rcCameraEnabled || !(mc.getCameraEntity() instanceof RcCarEntity car)) {
            return;
        }

        float partialTick = (float) event.getPartialTick();
        float targetYaw = Mth.rotLerp(partialTick, car.yRotO, car.getYRot());

        long now = System.nanoTime();
        float dt = lastCamFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastCamFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
        lastCamFrameNanos = now;

        if (!cameraYawInitialized) {
            smoothCamYaw = targetYaw;
            cameraYawInitialized = true;
        } else {
            // Frame-rate independent chase-cam yaw lag so drifting reveals the car's side profile cleanly!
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
        if (!rcCameraEnabled || !(mc.getCameraEntity() instanceof RcCarEntity car)) {
            return;
        }
        long now = System.nanoTime();
        float dt = lastDistFrameNanos == 0L ? 0.016F : Mth.clamp((now - lastDistFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
        lastDistFrameNanos = now;

        float targetDist = car.isBoosting() ? 2.8F : 2.35F;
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
            // Prevent client-side gravity from pulling the standing character into the void when the
            // client's chunk cache is shifted far away around the RC Follow-Camera!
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

            // Release early once the floor chunk under the player's feet has finished streaming back!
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
        lastControlledEntityId = -1;
        rcCameraEnabled = false;
        clientAnchorPos = null;
        exitFloorWaitTicks = 0;
        cameraYawInitialized = false;
        hasPendingInput = false;
        CardUnboxAnimation.clear();
        ClientRaceHudState.clear();
    }
}
