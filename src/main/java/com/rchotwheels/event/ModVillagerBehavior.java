package com.rchotwheels.event;

import com.rchotwheels.block.ArenaSiteBlockEntity;
import com.rchotwheels.block.RcStallBlock;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.registry.ModVillagers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Optional;

/**
 * Keeps RC Hot Wheels Dealer villagers close to their claimed RC Hot Wheels Stall
 * so players can always find their trader easily!
 */
public final class ModVillagerBehavior {
    private static final double SOFT_LEASH_DISTANCE = 8.0;
    private static final double HARD_RETURN_DISTANCE = 20.0;

    private ModVillagerBehavior() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager)) {
            return;
        }
        Level level = villager.level();
        if (level.isClientSide || villager.tickCount % 20 != 0 || villager.isRemoved()) {
            return;
        }
        if (villager.getVillagerData().getProfession() != ModVillagers.RC_DEALER.get()) {
            return;
        }
        // Let the villager roam the whole construction site freely while building an arena!
        if (villager.getTags().contains(ArenaSiteBlockEntity.BUILDING_TAG)) {
            return;
        }

        Optional<GlobalPos> jobSiteOpt = villager.getBrain().getMemory(MemoryModuleType.JOB_SITE);
        if (jobSiteOpt.isEmpty()) {
            return;
        }

        GlobalPos jobSite = jobSiteOpt.get();
        if (!jobSite.dimension().equals(level.dimension())) {
            return;
        }

        BlockPos stallPos = jobSite.pos();
        BlockState stallState = level.getBlockState(stallPos);
        if (!stallState.is(ModBlocks.RC_STALL.get())) {
            return;
        }

        double distSqr = villager.distanceToSqr(stallPos.getX() + 0.5, stallPos.getY(), stallPos.getZ() + 0.5);

        // Allow sleeping in a nearby bed within 12 blocks of the stall
        if (villager.isSleeping() && distSqr <= 12.0 * 12.0) {
            return;
        }

        // Compute the cozy spot right behind/beside the stall counter
        BlockPos standPos = findSafeSpotNearStall(level, stallPos, stallState);

        // If somehow pushed far away (>20 blocks), safely bring the dealer back to their stall
        if (distSqr > HARD_RETURN_DISTANCE * HARD_RETURN_DISTANCE) {
            villager.getNavigation().stop();
            villager.teleportTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return;
        }

        // If wandering >8 blocks away, steer the dealer right back to their RC Stall
        if (distSqr > SOFT_LEASH_DISTANCE * SOFT_LEASH_DISTANCE) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(standPos, 0.65F, 1));
            villager.getNavigation().moveTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5, 0.65);
        }
    }

    private static BlockPos findSafeSpotNearStall(Level level, BlockPos stallPos, BlockState stallState) {
        // Prefer standing behind the stall (opposite its front facing), then other adjacent sides
        Direction front = stallState.hasProperty(RcStallBlock.FACING)
                ? stallState.getValue(RcStallBlock.FACING)
                : Direction.NORTH;
        Direction[] order = new Direction[]{
                front.getOpposite(),
                front.getClockWise(),
                front.getCounterClockWise(),
                front
        };

        for (Direction dir : order) {
            BlockPos candidate = stallPos.relative(dir);
            if (isStandable(level, candidate)) {
                return candidate;
            }
        }
        return stallPos.above();
    }

    private static boolean isStandable(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }
}
