package com.rchotwheels.item;

import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.registry.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class RcControllerItem extends Item {
    public RcControllerItem(Properties properties) {
        super(properties);
    }

    public static @Nullable UUID getLinkedCarUuid(ItemStack stack) {
        return stack.get(ModDataComponents.LINKED_CAR_UUID.get());
    }

    public static void linkCar(ItemStack stack, RcCarEntity car, @Nullable Player player) {
        linkEntity(stack, car, player);
    }

    public static void linkEntity(ItemStack stack, Entity vehicle, @Nullable Player player) {
        stack.set(ModDataComponents.LINKED_CAR_UUID.get(), vehicle.getUUID());
        if (player != null) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.6F);
            String key = (vehicle instanceof RcMilitaryEntity)
                    ? "message.rchotwheels.paired_military"
                    : "message.rchotwheels.paired";
            player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GREEN), true);
        }
    }

    public static @Nullable RcCarEntity findLinkedCar(Level level, Player player, ItemStack stack) {
        Entity e = findLinkedVehicle(level, player, stack);
        return (e instanceof RcCarEntity car) ? car : null;
    }

    public static @Nullable RcMilitaryEntity findLinkedMilitary(Level level, Player player, ItemStack stack) {
        Entity e = findLinkedVehicle(level, player, stack);
        return (e instanceof RcMilitaryEntity mil) ? mil : null;
    }

    public static @Nullable Entity findLinkedVehicle(Level level, Player player, ItemStack stack) {
        UUID linked = getLinkedCarUuid(stack);
        if (linked == null) {
            return null;
        }
        if (level instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(linked);
            if ((entity instanceof RcCarEntity || entity instanceof RcMilitaryEntity) && !entity.isRemoved()) {
                return entity;
            }
            return null;
        }
        AABB searchBox = player.getBoundingBox().inflate(RcCarEntity.MAX_CONTROL_RANGE);
        List<RcCarEntity> cars = level.getEntitiesOfClass(RcCarEntity.class, searchBox,
                car -> !car.isRemoved() && linked.equals(car.getUUID()));
        if (!cars.isEmpty()) {
            return cars.getFirst();
        }
        List<RcMilitaryEntity> mils = level.getEntitiesOfClass(RcMilitaryEntity.class, searchBox,
                m -> !m.isRemoved() && linked.equals(m.getUUID()));
        return mils.isEmpty() ? null : mils.getFirst();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            UUID linked = getLinkedCarUuid(stack);
            Entity existing = linked != null ? findLinkedVehicle(level, player, stack) : null;

            // Sneak + Right-Click or using an unpaired/missing controller auto-pairs nearest RC car or military vehicle
            if (player.isShiftKeyDown() || existing == null) {
                Entity nearest = findNearestVehicle(level, player);
                if (nearest != null) {
                    linkEntity(stack, nearest, player);
                } else {
                    player.displayClientMessage(
                            Component.translatable("message.rchotwheels.no_car_found").withStyle(ChatFormatting.RED),
                            true
                    );
                }
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    private static @Nullable Entity findNearestVehicle(Level level, Player player) {
        AABB searchBox = player.getBoundingBox().inflate(64.0);
        List<Entity> candidates = new ArrayList<>();
        candidates.addAll(level.getEntitiesOfClass(RcCarEntity.class, searchBox, c -> !c.isRemoved() && !c.isAiRacer()));
        candidates.addAll(level.getEntitiesOfClass(RcMilitaryEntity.class, searchBox, m -> !m.isRemoved() && !m.isAiControlled()));
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.stream()
                .min(Comparator
                        .comparing((Entity e) -> !isOwnedBy(e, player.getUUID()))
                        .thenComparingDouble(e -> e.distanceToSqr(player)))
                .orElse(null);
    }

    private static boolean isOwnedBy(Entity e, UUID playerId) {
        if (e instanceof RcCarEntity c) return playerId.equals(c.getOwnerUuid());
        if (e instanceof RcMilitaryEntity m) return playerId.equals(m.getOwnerUuid());
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getLinkedCarUuid(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        UUID linked = getLinkedCarUuid(stack);
        if (linked != null) {
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.controller.paired")
                    .withStyle(ChatFormatting.GREEN));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.controller.unpaired")
                    .withStyle(ChatFormatting.YELLOW));
        }
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.controller.controls_drive")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.controller.controls_drift_boost")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.controller.controls_camera")
                .withStyle(ChatFormatting.AQUA));
    }
}
