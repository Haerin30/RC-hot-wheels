package com.rchotwheels.item;

import com.rchotwheels.block.ArenaSiteBlock;
import com.rchotwheels.block.ArenaSiteBlockEntity;
import com.rchotwheels.network.ArenaConfirmOpenPayload;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.world.ArenaSiteValidator;
import com.rchotwheels.world.ArenaType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;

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

        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            ArenaSiteValidator.ValidationReport report = ArenaSiteValidator.scan(serverLevel, stakePos, facing, this.arenaType);
            ArenaSiteValidator.spawnFootprintPreviewParticles(serverLevel, stakePos, facing, this.arenaType, report.riskLevel());

            level.playSound(null, stakePos,
                    report.riskLevel() == ArenaSiteValidator.RiskLevel.DANGER
                            ? SoundEvents.NOTE_BLOCK_BASS.value()
                            : SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT,
                    SoundSource.PLAYERS, 0.85F,
                    report.riskLevel() == ArenaSiteValidator.RiskLevel.DANGER ? 0.75F : 1.1F);

            boolean mainHand = context.getHand() == InteractionHand.MAIN_HAND;
            PacketDistributor.sendToPlayer(
                    serverPlayer,
                    ArenaConfirmOpenPayload.fromReport(stakePos, facing, this.arenaType.getId(), mainHand, report)
            );
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /**
     * Places the Arena Construction Stake and begins live villager construction
     * after the player confirms in the validation popup.
     */
    public static void placeArenaSite(ServerLevel serverLevel, ServerPlayer player, BlockPos stakePos,
                                      Direction facing, ArenaType arenaType, ItemStack blueprintStack) {
        BlockState stakeState = ModBlocks.ARENA_SITE.get().defaultBlockState()
                .setValue(ArenaSiteBlock.FACING, facing);
        serverLevel.setBlock(stakePos, stakeState, Block.UPDATE_ALL);

        if (serverLevel.getBlockEntity(stakePos) instanceof ArenaSiteBlockEntity siteBe) {
            siteBe.initializeSite(serverLevel, player, arenaType);
        }

        serverLevel.playSound(null, stakePos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 1.1F);
        serverLevel.playSound(null, stakePos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9F, 1.05F);

        if (player != null) {
            player.displayClientMessage(
                    Component.translatable("message.rchotwheels.arena_started").withStyle(ChatFormatting.GOLD),
                    true
            );
            if (!player.getAbilities().instabuild) {
                blueprintStack.shrink(1);
            }
        }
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
        } else if (this.arenaType == ArenaType.BATTLE_ARENA) {
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.battle_blueprint.size")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.battle_blueprint.use")
                    .withStyle(ChatFormatting.GRAY));
            tooltipComponents.add(Component.translatable("tooltip.rchotwheels.battle_blueprint.warning")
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
