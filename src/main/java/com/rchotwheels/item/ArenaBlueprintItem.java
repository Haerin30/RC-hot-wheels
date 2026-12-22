package com.rchotwheels.item;

import com.rchotwheels.block.ArenaSiteBlock;
import com.rchotwheels.block.ArenaSiteBlockEntity;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.world.ArenaType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Arena Blueprint item supporting multiple stadium scales (55x47 Grand Prix & 101x101 World Championship Mega Circuit).
 */
public class ArenaBlueprintItem extends Item {
    private final ArenaType arenaType;

    public ArenaBlueprintItem(ArenaType arenaType, Properties properties) {
        super(properties);
        this.arenaType = arenaType;
    }

    public ArenaType getArenaType() {
        return arenaType;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.arenaType == ArenaType.MEGA_CIRCUIT;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        BlockPos stakePos = level.getBlockState(clickedPos).canBeReplaced()
                ? clickedPos
                : clickedPos.relative(context.getClickedFace());

        if (!level.getBlockState(stakePos).canBeReplaced()) {
            return InteractionResult.FAIL;
        }

        Player player = context.getPlayer();
        Direction facing = player != null ? player.getDirection() : Direction.NORTH;

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            BlockState stakeState = ModBlocks.ARENA_SITE.get().defaultBlockState()
                    .setValue(ArenaSiteBlock.FACING, facing);
            level.setBlock(stakePos, stakeState, Block.UPDATE_ALL);

            if (level.getBlockEntity(stakePos) instanceof ArenaSiteBlockEntity siteBe) {
                siteBe.initializeSite(serverLevel, player instanceof ServerPlayer sp ? sp : null, this.arenaType);
            }

            level.playSound(null, stakePos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 1.1F);
            level.playSound(null, stakePos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9F, 1.05F);

            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.rchotwheels.arena_started").withStyle(ChatFormatting.GOLD),
                        true
                );
                if (!player.getAbilities().instabuild) {
                    context.getItemInHand().shrink(1);
                }
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        if (this.arenaType == ArenaType.MEGA_CIRCUIT) {
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mega_blueprint.size")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mega_blueprint.use")
                    .withStyle(ChatFormatting.GRAY));
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.mega_blueprint.warning")
                    .withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.arena_blueprint.size")
                    .withStyle(ChatFormatting.GOLD));
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.arena_blueprint.use")
                    .withStyle(ChatFormatting.GRAY));
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.arena_blueprint.warning")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
