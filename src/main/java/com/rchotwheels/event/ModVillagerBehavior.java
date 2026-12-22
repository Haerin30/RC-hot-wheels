package com.rchotwheels.event;

import com.rchotwheels.block.ArenaSiteBlockEntity;
import com.rchotwheels.block.BattlePodiumBlock;
import com.rchotwheels.block.BattlePodiumBlockEntity;
import com.rchotwheels.block.MilitaryStallBlock;
import com.rchotwheels.block.RacePodiumBlock;
import com.rchotwheels.block.RacePodiumBlockEntity;
import com.rchotwheels.block.RcStallBlock;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.registry.ModVillagers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Keeps RC Hot Wheels Dealer villagers near their RC Stall and RC Race Organizer villagers
 * near their Race Control Podium, and lets both defend themselves against attacking zombies!
 */
public final class ModVillagerBehavior {
    private static final double SOFT_LEASH_DISTANCE = 8.0;
    private static final double HARD_RETURN_DISTANCE = 20.0;

    private static final double DEFENSE_SCAN_RADIUS = 8.5;
    private static final double MELEE_RANGE = 3.1;
    private static final float MELEE_DAMAGE = 5.5F;
    private static final float RANGED_DAMAGE = 3.5F;
    private static final int MELEE_COOLDOWN_TICKS = 16;
    private static final int RANGED_COOLDOWN_TICKS = 26;
    private static final String DEFENSE_CD_KEY = "rchotwheels_defense_cd";

    // Automatic trade restock every 5 to 10 minutes (6,000 - 12,000 ticks)
    private static final int RESTOCK_MIN_TICKS = 20 * 60 * 5;
    private static final int RESTOCK_MAX_TICKS = 20 * 60 * 10;
    private static final String NEXT_RESTOCK_KEY = "rchotwheels_next_restock";

    private ModVillagerBehavior() {}

    @SubscribeEvent
    public static void onVillagerInteract(PlayerInteractEvent.EntityInteract event) {
        if (!event.getLevel().isClientSide && event.getTarget() instanceof Villager villager) {
            ModVillagerTrades.ensureAllTradesUnlocked(villager);
        }
    }

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Villager villager)) {
            return;
        }
        if (!(villager.level() instanceof ServerLevel serverLevel) || villager.isRemoved()) {
            return;
        }
        if (!isRcStaff(villager)) {
            return;
        }

        if (event.getSource().getEntity() instanceof LivingEntity attacker && isHostileThreat(attacker, villager)) {
            // Pit-crew racing gear softens incoming zombie/monster hits
            event.setAmount(event.getAmount() * 0.65F);
            // Immediate counter-attack if off cooldown
            tryDefendAgainst(serverLevel, villager, attacker);
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Villager villager)) {
            return;
        }
        Level level = villager.level();
        if (level.isClientSide || villager.isRemoved() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        VillagerProfession prof = villager.getVillagerData().getProfession();
        boolean isDealer = prof == ModVillagers.RC_DEALER.get();
        boolean isOrganizer = prof == ModVillagers.RACE_ORGANIZER.get();
        boolean isMilDealer = prof == ModVillagers.MILITARY_DEALER.get();
        boolean isBattleOrg = prof == ModVillagers.BATTLE_ORGANIZER.get();
        boolean isArenaPlayer = villager.getTags().contains(RacePodiumBlockEntity.ARENA_PLAYER_TAG)
                || villager.getTags().contains(BattlePodiumBlockEntity.BATTLE_NPC_TAG);
        if (!isDealer && !isOrganizer && !isMilDealer && !isBattleOrg && !isArenaPlayer) {
            return;
        }

        // Active zombie / attacker self-defense (checked every 4 ticks for snappy combat)
        if (villager.tickCount % 4 == 0 && !villager.isBaby()) {
            LivingEntity threat = findNearestThreat(serverLevel, villager);
            if (threat != null) {
                tryDefendAgainst(serverLevel, villager, threat);
            } else if (villager.tickCount % 80 == 0 && villager.getHealth() < villager.getMaxHealth()) {
                // Gentle out-of-combat recovery so staff heal up after fending off zombies
                villager.heal(1.0F);
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        villager.getX(), villager.getY() + 1.4, villager.getZ(),
                        2, 0.25, 0.25, 0.25, 0.02);
            }
        }

        // Job-site tethering, instant Master trade unlock & 5-10 min auto-restock (checked once per second)
        if (villager.tickCount % 20 != 0 || isArenaPlayer) {
            return;
        }

        // Ensure all RC Dealer & Race Organizer trades are immediately unlocked at Master Level 5!
        ModVillagerTrades.ensureAllTradesUnlocked(villager);
        tickAutoRestock(serverLevel, villager);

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
        boolean validSite = (isDealer && siteState.is(ModBlocks.RC_STALL.get()))
                || (isOrganizer && siteState.is(ModBlocks.RACE_PODIUM.get()))
                || (isMilDealer && siteState.is(ModBlocks.MILITARY_STALL.get()))
                || (isBattleOrg && siteState.is(ModBlocks.BATTLE_PODIUM.get()));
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

    private static void tickAutoRestock(ServerLevel level, Villager villager) {
        long now = level.getGameTime();
        long nextRestock = villager.getPersistentData().getLong(NEXT_RESTOCK_KEY);
        if (nextRestock <= 0L) {
            long delay = RESTOCK_MIN_TICKS + level.random.nextInt(RESTOCK_MAX_TICKS - RESTOCK_MIN_TICKS + 1);
            villager.getPersistentData().putLong(NEXT_RESTOCK_KEY, now + delay);
            return;
        }
        if (now < nextRestock) {
            return;
        }

        boolean restockedAny = false;
        for (MerchantOffer offer : villager.getOffers()) {
            if (offer.getUses() > 0) {
                offer.resetUses();
                restockedAny = true;
            }
        }

        if (restockedAny) {
            level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_WORK_TOOLSMITH,
                    SoundSource.NEUTRAL, 0.85F, 1.1F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    villager.getX(), villager.getY() + 1.4, villager.getZ(),
                    8, 0.35, 0.35, 0.35, 0.04);
        }

        long nextDelay = RESTOCK_MIN_TICKS + level.random.nextInt(RESTOCK_MAX_TICKS - RESTOCK_MIN_TICKS + 1);
        villager.getPersistentData().putLong(NEXT_RESTOCK_KEY, now + nextDelay);
    }

    private static boolean isRcStaff(Villager villager) {
        VillagerProfession prof = villager.getVillagerData().getProfession();
        return prof == ModVillagers.RC_DEALER.get()
                || prof == ModVillagers.RACE_ORGANIZER.get()
                || prof == ModVillagers.MILITARY_DEALER.get()
                || prof == ModVillagers.BATTLE_ORGANIZER.get()
                || villager.getTags().contains(RacePodiumBlockEntity.ARENA_PLAYER_TAG)
                || villager.getTags().contains(BattlePodiumBlockEntity.BATTLE_NPC_TAG);
    }

    private static boolean isHostileThreat(LivingEntity entity, Villager villager) {
        if (!entity.isAlive() || entity.isRemoved()) {
            return false;
        }
        if (entity instanceof Zombie) {
            return true;
        }
        if (entity instanceof Monster monster) {
            if (villager.equals(monster.getTarget())) {
                return true;
            }
            if (entity.equals(villager.getLastHurtByMob())) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable LivingEntity findNearestThreat(ServerLevel level, Villager villager) {
        LivingEntity lastAttacker = villager.getLastHurtByMob();
        if (lastAttacker != null
                && isHostileThreat(lastAttacker, villager)
                && lastAttacker.distanceToSqr(villager) <= DEFENSE_SCAN_RADIUS * DEFENSE_SCAN_RADIUS
                && villager.hasLineOfSight(lastAttacker)) {
            return lastAttacker;
        }

        AABB box = villager.getBoundingBox().inflate(DEFENSE_SCAN_RADIUS, 4.0, DEFENSE_SCAN_RADIUS);
        List<Monster> monsters = level.getEntitiesOfClass(Monster.class, box,
                m -> isHostileThreat(m, villager) && villager.hasLineOfSight(m));
        if (monsters.isEmpty()) {
            return null;
        }
        return monsters.stream()
                .min(Comparator
                        .comparing((Monster m) -> !villager.equals(m.getTarget()))
                        .thenComparingDouble(m -> m.distanceToSqr(villager)))
                .orElse(null);
    }

    private static void tryDefendAgainst(ServerLevel level, Villager villager, LivingEntity threat) {
        long now = level.getGameTime();
        long readyAt = villager.getPersistentData().getLong(DEFENSE_CD_KEY);
        villager.getLookControl().setLookAt(threat, 40.0F, 40.0F);
        if (now < readyAt) {
            return;
        }

        double distSqr = villager.distanceToSqr(threat);
        Vec3 away = threat.position().subtract(villager.position());
        double horizLen = Math.max(0.001, Math.hypot(away.x, away.z));
        double pushX = away.x / horizLen;
        double pushZ = away.z / horizLen;

        villager.swing(InteractionHand.MAIN_HAND);

        if (distSqr <= MELEE_RANGE * MELEE_RANGE) {
            // Close-range pit-crew wrench strike with strong knockback!
            threat.hurt(level.damageSources().mobAttack(villager), MELEE_DAMAGE);
            threat.push(pushX * 0.62, 0.30, pushZ * 0.62);
            threat.hurtMarked = true;
            if (threat instanceof Mob mob) {
                mob.setTarget(villager);
            }

            level.playSound(null, villager.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK,
                    SoundSource.NEUTRAL, 0.9F, 1.05F);
            level.playSound(null, villager.blockPosition(), SoundEvents.VILLAGER_NO,
                    SoundSource.NEUTRAL, 0.6F, 1.15F);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                    threat.getX(), threat.getY() + 1.0, threat.getZ(),
                    1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.CRIT,
                    threat.getX(), threat.getY() + 1.0, threat.getZ(),
                    8, 0.3, 0.3, 0.3, 0.12);

            villager.getPersistentData().putLong(DEFENSE_CD_KEY, now + MELEE_COOLDOWN_TICKS);
        } else if (distSqr <= DEFENSE_SCAN_RADIUS * DEFENSE_SCAN_RADIUS) {
            // Mid-range turbo spark / wrench toss to keep zombies away from the stall & podium!
            Vec3 from = villager.getEyePosition();
            Vec3 to = threat.getEyePosition();
            for (int i = 1; i <= 7; i++) {
                double t = i / 7.0;
                double px = from.x + (to.x - from.x) * t;
                double py = from.y + (to.y - from.y) * t;
                double pz = from.z + (to.z - from.z) * t;
                level.sendParticles(i % 2 == 0 ? ParticleTypes.FLAME : ParticleTypes.CRIT,
                        px, py, pz, 1, 0.03, 0.03, 0.03, 0.01);
            }

            threat.hurt(level.damageSources().mobAttack(villager), RANGED_DAMAGE);
            threat.push(pushX * 0.42, 0.22, pushZ * 0.42);
            threat.hurtMarked = true;

            level.playSound(null, villager.blockPosition(), SoundEvents.SNOWBALL_THROW,
                    SoundSource.NEUTRAL, 0.85F, 0.8F);
            level.playSound(null, threat.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.NEUTRAL, 0.75F, 1.2F);
            level.sendParticles(ParticleTypes.CRIT,
                    threat.getX(), threat.getY() + 1.1, threat.getZ(),
                    6, 0.25, 0.25, 0.25, 0.08);

            villager.getPersistentData().putLong(DEFENSE_CD_KEY, now + RANGED_COOLDOWN_TICKS);
        }
    }

    private static BlockPos findSafeSpotNearSite(Level level, BlockPos sitePos, BlockState siteState) {
        Direction front = Direction.NORTH;
        if (siteState.hasProperty(RcStallBlock.FACING)) {
            front = siteState.getValue(RcStallBlock.FACING);
        } else if (siteState.hasProperty(RacePodiumBlock.FACING)) {
            front = siteState.getValue(RacePodiumBlock.FACING);
        } else if (siteState.hasProperty(MilitaryStallBlock.FACING)) {
            front = siteState.getValue(MilitaryStallBlock.FACING);
        } else if (siteState.hasProperty(BattlePodiumBlock.FACING)) {
            front = siteState.getValue(BattlePodiumBlock.FACING);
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
