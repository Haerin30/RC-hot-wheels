package com.rchotwheels.item;

import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.entity.RcMilitaryEntity;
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
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Deployable RC Military Vehicle (Main Battle Tank or SPAA) item.
 */
public class RcMilitaryItem extends Item {
    private final MilitaryVariant variant;

    public RcMilitaryItem(MilitaryVariant variant, Properties properties) {
        super(properties);
        this.variant = variant;
    }

    public MilitaryVariant getVariant() {
        return variant;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        Direction face = context.getClickedFace();
        Vec3 clickLoc = context.getClickLocation();

        double spawnX = face == Direction.UP ? clickLoc.x : clickedPos.getX() + 0.5 + face.getStepX() * 0.7;
        double spawnY = face == Direction.UP ? clickLoc.y + 0.02 : clickedPos.getY() + 0.1;
        double spawnZ = face == Direction.UP ? clickLoc.z : clickedPos.getZ() + 0.5 + face.getStepZ() * 0.7;

        Player player = context.getPlayer();
        float yaw = player != null ? player.getYRot() : 0.0F;

        if (!level.isClientSide) {
            RcMilitaryEntity vehicle = ModEntities.RC_MILITARY.get().create(level);
            if (vehicle == null) {
                return InteractionResult.FAIL;
            }
            vehicle.setVariant(this.variant);
            if (player != null) {
                vehicle.setOwnerUuid(player.getUUID());
            }
            vehicle.placeOnBattleSpawn(new Vec3(spawnX, spawnY, spawnZ), yaw);
            level.addFreshEntity(vehicle);

            level.playSound(null, spawnX, spawnY, spawnZ,
                    SoundEvents.IRON_GOLEM_STEP, SoundSource.PLAYERS, 0.9F, 1.15F);

            if (player != null) {
                autoPairController(player, vehicle);
                if (!player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void autoPairController(Player player, RcMilitaryEntity vehicle) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack inv = player.getInventory().getItem(i);
            if (inv.getItem() instanceof RcControllerItem && RcControllerItem.getLinkedCarUuid(inv) == null) {
                RcControllerItem.linkEntity(inv, vehicle, player);
                return;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.literal(this.variant.getRoleLabel() + " • 4 Lives (♥♥♥♥)")
                .withStyle(this.variant.getColor(), ChatFormatting.BOLD));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.military.place")
                .withStyle(ChatFormatting.GRAY));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.military.fire")
                .withStyle(ChatFormatting.YELLOW));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.military.pickup")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
