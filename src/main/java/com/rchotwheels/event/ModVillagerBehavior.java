package com.rchotwheels.event;

import com.rchotwheels.block.ArenaSiteBlockEntity;
import com.rchotwheels.block.RacePodiumBlock;
import com.rchotwheels.block.RcStallBlock;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.registry.ModVillagers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Optional;

/**
 * Keeps RC Hot Wheels Dealer villagers near their RC Stall and RC Race Organizer villagers
 * near their Race Control Podium so players can always find them easily!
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
        VillagerProfession prof = villager.getVillagerData().getProfession();
        boolean isDealer = prof == ModVillagers.RC_DEALER.get();
        boolean isOrganizer = prof == ModVillagers.RACE_ORGANIZER.get();
        if (!isDealer && !isOrganizer) {
            return;
        }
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

        BlockPos sitePos = jobSite.pos();
        BlockState siteState = level.getBlockState(sitePos);
        boolean validSite = isDealer
                ? siteState.is(ModBlocks.RC_STALL.get())
                : siteState.is(ModBlocks.RACE_PODIUM.get());
        if (!validSite) {
            return;
        }

        double distSqr = villager.distanceToSqr(sitePos.getX() + 0.5, sitePos.getY(), sitePos.getZ() + 0.5);

        if (villager.isSleeping() && distSqr <= 12.0 * 12.0) {
            return;
        }

        BlockPos standPos = findSafeSpotNearSite(level, sitePos, siteState);

        if (distSqr > HARD_RETURN_DISTANCE * HARD_RETURN_DISTANCE) {
            villager.getNavigation().stop();
            villager.teleportTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5);
            villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            return;
        }

        if (distSqr > SOFT_LEASH_DISTANCE * SOFT_LEASH_DISTANCE) {
            villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(standPos, 0.65F, 1));
            villager.getNavigation().moveTo(standPos.getX() + 0.5, standPos.getY(), standPos.getZ() + 0.5, 0.65);
        }
    }

    private static BlockPos findSafeSpotNearSite(Level level, BlockPos sitePos, BlockState siteState) {
        Direction front = Direction.NORTH;
        if (siteState.hasProperty(RcStallBlock.FACING)) {
            front = siteState.getValue(RcStallBlock.FACING);
        } else if (siteState.hasProperty(RacePodiumBlock.FACING)) {
            front = siteState.getValue(RacePodiumBlock.FACING);
        }
        Direction[] order = new Direction[]{
                front.getOpposite(),
                front.getClockWise(),
                front.getCounterClockWise(),
                front
        };

        for (Direction dir : order) {
            BlockPos candidate = sitePos.relative(dir);
            if (isStandable(level, candidate)) {
                return candidate;
            }
        }
        return sitePos.above();
    }

    private static boolean isStandable(Level level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty();
    }
}
