package com.rchotwheels.item;

import com.rchotwheels.entity.RcCarEntity;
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
        stack.set(ModDataComponents.LINKED_CAR_UUID.get(), car.getUUID());
        if (player != null) {
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.6F);
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.paired").withStyle(ChatFormatting.GREEN),
                    true
            );
        }
    }

    public static @Nullable RcCarEntity findLinkedCar(Level level, Player player, ItemStack stack) {
        UUID linked = getLinkedCarUuid(stack);
        if (linked == null) {
            return null;
        }
        if (level instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(linked);
            return (entity instanceof RcCarEntity car && !car.isRemoved()) ? car : null;
        }
        AABB searchBox = player.getBoundingBox().inflate(RcCarEntity.MAX_CONTROL_RANGE);
        List<RcCarEntity> cars = level.getEntitiesOfClass(RcCarEntity.class, searchBox,
                car -> !car.isRemoved() && linked.equals(car.getUUID()));
        return cars.isEmpty() ? null : cars.getFirst();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            UUID linked = getLinkedCarUuid(stack);
            RcCarEntity existing = linked != null ? findLinkedCar(level, player, stack) : null;

            // Sneak + Right-Click or using an unpaired/missing controller auto-pairs nearest car
            if (player.isShiftKeyDown() || existing == null) {
                RcCarEntity nearest = findNearestCar(level, player);
                if (nearest != null) {
                    linkCar(stack, nearest, player);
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

    private static @Nullable RcCarEntity findNearestCar(Level level, Player player) {
        AABB searchBox = player.getBoundingBox().inflate(64.0);
        List<RcCarEntity> cars = level.getEntitiesOfClass(RcCarEntity.class, searchBox, car -> !car.isRemoved());
        if (cars.isEmpty()) {
            return null;
        }
        // Prefer cars owned by this player, then closest distance
        return cars.stream()
                .min(Comparator
                        .comparing((RcCarEntity c) -> !player.getUUID().equals(c.getOwnerUuid()))
                        .thenComparingDouble(c -> c.distanceToSqr(player)))
                .orElse(null);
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
