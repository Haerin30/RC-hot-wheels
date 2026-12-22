package com.rchotwheels.item;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class RcCarItem extends Item {
    private final CarVariant variant;

    public RcCarItem(CarVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
    }

    public CarVariant getVariant() {
        return variant;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState state = level.getBlockState(clickedPos);

        Vec3 spawnPos;
        if (state.getCollisionShape(level, clickedPos).isEmpty()) {
            spawnPos = Vec3.atBottomCenterOf(clickedPos);
        } else {
            Vec3 clickLoc = context.getClickLocation();
            spawnPos = new Vec3(
                    clickLoc.x + face.getStepX() * 0.35,
                    face == Direction.UP ? clickLoc.y + 0.02 : clickLoc.y,
                    clickLoc.z + face.getStepZ() * 0.35
            );
        }

        RcCarEntity car = ModEntities.RC_CAR.get().create(level);
        if (car == null) {
            return InteractionResult.FAIL;
        }

        Player player = context.getPlayer();
        float yaw = player != null ? player.getYRot() : 0.0F;
        car.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, yaw, 0.0F);
        car.setVariant(this.variant);

        if (!level.noCollision(car, car.getBoundingBox())) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            if (player != null) {
                car.setOwnerUuid(player.getUUID());
            }
            level.addFreshEntity(car);
            level.playSound(null, car.getX(), car.getY(), car.getZ(),
                    SoundEvents.METAL_PLACE, SoundSource.PLAYERS, 0.8F, 1.35F);

            if (player != null) {
                autoPairController(player, car);
                if (!player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void autoPairController(Player player, RcCarEntity car) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (invStack.getItem() instanceof RcControllerItem && RcControllerItem.getLinkedCarUuid(invStack) == null) {
                RcControllerItem.linkCar(invStack, car, player);
                return;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.literal(this.variant.getRarityLabel() + " Edition")
                .withStyle(this.variant.getRarityColor()));
        int topKmh = Math.round(this.variant.getMaxBoostSpeed() * 118.0F);
        tooltipComponents.add(Component.literal("Top Boost Speed: " + topKmh + " KM/H")
                .withStyle(ChatFormatting.YELLOW));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.rc_car.place")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.rc_car.pickup")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
