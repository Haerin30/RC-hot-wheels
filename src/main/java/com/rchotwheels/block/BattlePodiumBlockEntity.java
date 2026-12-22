package com.rchotwheels.block;

import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.event.BattleEventManager;
import com.rchotwheels.registry.ModBlockEntities;
import com.rchotwheels.registry.ModEntities;
import com.rchotwheels.registry.ModItems;
import com.rchotwheels.world.ArenaType;
import com.rchotwheels.world.BattleArenaLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Stores Battle Arena metadata and manages 4 ambient Villager Military Commanders
 * stationed at perimeter bunkers actively playing mock RC Tank & SPAA skirmishes!
 */
public class BattlePodiumBlockEntity extends BlockEntity {
    public static final String BATTLE_NPC_TAG = "rchotwheels_battle_npc";
    public static final int AMBIENT_COMMANDER_COUNT = 4;

    private static final String[] COMMANDER_NAMES = {"Sgt. Rex", "Cpl. Nova", "Lt. Vance", "Pvt. Kira"};
    private static final MilitaryVariant[] COMMANDER_VEHICLES = {
            MilitaryVariant.ABRAMS_TANK,
            MilitaryVariant.GEPARD_SPAA,
            MilitaryVariant.TIGER_TANK,
            MilitaryVariant.SHILKA_SPAA
    };
    private static final double ACTIVE_RADIUS_SQR = 115.0 * 115.0;

    private boolean hasArenaData = false;
    private BlockPos arenaCenter = BlockPos.ZERO;
    private Direction arenaFacing = Direction.NORTH;

    private final @Nullable UUID[] npcUuids = new UUID[AMBIENT_COMMANDER_COUNT];
    private final @Nullable UUID[] vehicleUuids = new UUID[AMBIENT_COMMANDER_COUNT];
    private final int[] patrolIndex = new int[AMBIENT_COMMANDER_COUNT];
    private @Nullable List<BlockPos> cachedNpcSpots = null;
    private @Nullable List<Vec3> cachedSpawnPoints = null;
    private @Nullable List<Vec3> cachedPatrolPoints = null;
    private int tickCounter = 0;
    private int resumeDelayTicks = 0;

    public BattlePodiumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BATTLE_PODIUM.get(), pos, state);
    }

    public void setArenaData(BlockPos centerGround, Direction facing) {
        this.hasArenaData = true;
        this.arenaCenter = centerGround.immutable();
        this.arenaFacing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        this.cachedNpcSpots = null;
        this.cachedSpawnPoints = null;
        this.cachedPatrolPoints = null;
        setChanged();
    }

    public boolean hasArenaData() {
        return this.hasArenaData;
    }

    public BlockPos getArenaCenter() {
        return this.hasArenaData ? this.arenaCenter : this.worldPosition.below();
    }

    public Direction getArenaFacing() {
        if (this.hasArenaData) {
            return this.arenaFacing;
        }
        return getBlockState().hasProperty(BattlePodiumBlock.FACING)
                ? getBlockState().getValue(BattlePodiumBlock.FACING)
                : Direction.NORTH;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BattlePodiumBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || !be.hasArenaData) {
            return;
        }
        be.tickAmbientSkirmish(sl);
    }

    private void tickAmbientSkirmish(ServerLevel level) {
        this.tickCounter++;

        boolean playerNearby = !level.getPlayers(p ->
                p.distanceToSqr(this.arenaCenter.getX() + 0.5, this.arenaCenter.getY(), this.arenaCenter.getZ() + 0.5) <= ACTIVE_RADIUS_SQR
        ).isEmpty();

        if (!playerNearby) {
            if (this.tickCounter % 40 == 0) {
                for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
                    RcMilitaryEntity v = resolveVehicle(level, i);
                    if (v != null) {
                        v.clearDriverInput();
                    }
                }
            }
            return;
        }

        ensureGeometryCache();
        boolean officialBattle = BattleEventManager.isBattleActiveNear(level, this.arenaCenter);

        if (this.tickCounter % 40 == 5) {
            ensureFourCommanders(level);
        }

        if (officialBattle) {
            cleanupAmbientVehicles(level);
            this.resumeDelayTicks = 60;
            if (this.tickCounter % 20 == 0) {
                for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
                    Villager npc = resolveNpc(level, i);
                    if (npc != null) {
                        npc.getLookControl().setLookAt(this.arenaCenter.getX() + 0.5, this.arenaCenter.getY() + 1.5, this.arenaCenter.getZ() + 0.5, 30.0F, 30.0F);
                    }
                }
            }
            return;
        }

        if (this.resumeDelayTicks > 0) {
            this.resumeDelayTicks--;
            return;
        }

        if (this.tickCounter % 30 == 10) {
            ensureFourVehicles(level);
        }

        // Drive & fight the 4 ambient RC Tanks & SPAAs across the battlefield!
        int patrolCount = this.cachedPatrolPoints.size();
        for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
            RcMilitaryEntity vehicle = resolveVehicle(level, i);
            Villager commander = resolveNpc(level, i);

            if (vehicle != null && !vehicle.isKnockedOut()) {
                // Find nearest opposing ambient vehicle to aim & shoot at!
                RcMilitaryEntity target = findNearestAmbientTarget(level, i, vehicle);
                Vec3 moveGoal = this.cachedPatrolPoints.get(Math.floorMod(this.patrolIndex[i], patrolCount));
                if (Math.hypot(vehicle.getX() - moveGoal.x, vehicle.getZ() - moveGoal.z) < 5.0) {
                    this.patrolIndex[i] = (this.patrolIndex[i] + 1) % patrolCount;
                    moveGoal = this.cachedPatrolPoints.get(this.patrolIndex[i]);
                }

                driveAndFightAi(vehicle, moveGoal, target);
            }

            if (commander != null && this.tickCounter % 10 == (i * 2)) {
                if (commander.getMainHandItem().getItem() != ModItems.RC_CONTROLLER.get()) {
                    commander.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RC_CONTROLLER.get()));
                }
                if (vehicle != null) {
                    commander.getLookControl().setLookAt(vehicle.getX(), vehicle.getY() + 0.4, vehicle.getZ(), 35.0F, 35.0F);
                    if (this.tickCounter % 50 == (i * 10)) {
                        commander.swing(InteractionHand.MAIN_HAND);
                    }
                }
                if (this.tickCounter % 40 == (i * 10)) {
                    BlockPos home = this.cachedNpcSpots.get(i);
                    double distSqr = commander.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                    if (distSqr > 16.0 * 16.0) {
                        commander.getNavigation().stop();
                        commander.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                    } else if (distSqr > 4.5 * 4.5) {
                        commander.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(home, 0.65F, 1));
                        commander.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.65);
                    }
                }
            }
        }
    }

    public static void driveAndFightAi(RcMilitaryEntity vehicle, Vec3 moveGoal, @Nullable RcMilitaryEntity target) {
        double dx = moveGoal.x - vehicle.getX();
        double dz = moveGoal.z - vehicle.getZ();
        float moveYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        float hullDiff = Mth.wrapDegrees(moveYaw - vehicle.getYRot());
        float steer = Mth.clamp(hullDiff / 24.0F, -1.0F, 1.0F);
        float throttle = Math.abs(hullDiff) > 65.0F ? 0.30F : 0.72F;

        float desiredTurretYaw = vehicle.getYRot();
        boolean fire = false;
        if (target != null && !target.isKnockedOut()) {
            double tdx = target.getX() - vehicle.getX();
            double tdz = target.getZ() - vehicle.getZ();
            double tDist = Math.hypot(tdx, tdz);
            desiredTurretYaw = (float) (Mth.atan2(-tdx, tdz) * Mth.RAD_TO_DEG);
            float aimDiff = Math.abs(Mth.wrapDegrees(desiredTurretYaw - vehicle.getTurretYaw()));
            if (tDist < 34.0 && aimDiff < 16.0F && vehicle.hasClearShotTo(target)) {
                fire = true;
            }
        }

        vehicle.applyAiInput(throttle, steer, desiredTurretYaw, fire, false);
    }

    private @Nullable RcMilitaryEntity findNearestAmbientTarget(ServerLevel level, int selfIdx, RcMilitaryEntity self) {
        RcMilitaryEntity best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (int j = 0; j < AMBIENT_COMMANDER_COUNT; j++) {
            if (j == selfIdx) continue;
            RcMilitaryEntity other = resolveVehicle(level, j);
            if (other == null || other.isKnockedOut()) continue;
            double d2 = self.distanceToSqr(other);
            if (d2 < bestDistSqr) {
                bestDistSqr = d2;
                best = other;
            }
        }
        return best;
    }

    private void ensureGeometryCache() {
        if (this.cachedNpcSpots == null) {
            this.cachedNpcSpots = ArenaType.BATTLE_ARENA.getArenaPlayerSpots(this.arenaCenter, this.arenaFacing);
        }
        if (this.cachedSpawnPoints == null) {
            this.cachedSpawnPoints = BattleArenaLayout.getBattleSpawnPoints(this.arenaCenter, this.arenaFacing);
        }
        if (this.cachedPatrolPoints == null) {
            this.cachedPatrolPoints = BattleArenaLayout.getPatrolPoints(this.arenaCenter, this.arenaFacing);
        }
    }

    private void ensureFourCommanders(ServerLevel level) {
        boolean dirty = false;
        for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
            if (resolveNpc(level, i) != null) continue;
            BlockPos spot = this.cachedNpcSpots.get(i);
            if (!level.isLoaded(spot)) continue;

            Villager npc = EntityType.VILLAGER.create(level);
            if (npc == null) continue;
            npc.setVillagerData(npc.getVillagerData().setProfession(VillagerProfession.NITWIT));
            npc.addTag(BATTLE_NPC_TAG);
            npc.setPersistenceRequired();
            npc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RC_CONTROLLER.get()));
            npc.setCustomName(Component.literal(COMMANDER_NAMES[i] + " (RC Armor)")
                    .withStyle(COMMANDER_VEHICLES[i].getColor()));
            npc.setCustomNameVisible(false);
            npc.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, this.arenaFacing.toYRot(), 0.0F);
            level.addFreshEntity(npc);

            this.npcUuids[i] = npc.getUUID();
            dirty = true;
        }
        if (dirty) setChanged();
    }

    private void ensureFourVehicles(ServerLevel level) {
        boolean dirty = false;
        int patrolCount = this.cachedPatrolPoints.size();
        for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
            if (resolveNpc(level, i) == null) continue;
            if (resolveVehicle(level, i) != null) continue;

            Vec3 spawn = this.cachedSpawnPoints.get(i % this.cachedSpawnPoints.size());
            BlockPos bp = BlockPos.containing(spawn.x, spawn.y, spawn.z);
            if (!level.isLoaded(bp)) continue;

            RcMilitaryEntity v = ModEntities.RC_MILITARY.get().create(level);
            if (v == null) continue;
            v.setVariant(COMMANDER_VEHICLES[i]);
            v.setAiControlled(true);
            v.setInOfficialBattle(false);
            v.setCustomName(Component.literal(COMMANDER_NAMES[i]).withStyle(COMMANDER_VEHICLES[i].getColor()));
            v.setCustomNameVisible(false);
            v.placeOnBattleSpawn(spawn, (i * 90.0F) % 360.0F);
            level.addFreshEntity(v);

            this.vehicleUuids[i] = v.getUUID();
            this.patrolIndex[i] = (i * 2) % patrolCount;
            dirty = true;
        }
        if (dirty) setChanged();
    }

    public void cleanupAmbientVehicles(ServerLevel level) {
        boolean dirty = false;
        for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
            RcMilitaryEntity v = resolveVehicle(level, i);
            if (v != null) {
                level.sendParticles(ParticleTypes.POOF, v.getX(), v.getY() + 0.35, v.getZ(),
                        6, 0.2, 0.15, 0.2, 0.03);
                v.discard();
            }
            if (this.vehicleUuids[i] != null) {
                this.vehicleUuids[i] = null;
                dirty = true;
            }
        }
        if (dirty) setChanged();
    }

    private @Nullable Villager resolveNpc(ServerLevel level, int index) {
        UUID id = this.npcUuids[index];
        if (id == null) return null;
        Entity e = level.getEntity(id);
        return (e instanceof Villager v && !v.isRemoved()) ? v : null;
    }

    private @Nullable RcMilitaryEntity resolveVehicle(ServerLevel level, int index) {
        UUID id = this.vehicleUuids[index];
        if (id == null) return null;
        Entity e = level.getEntity(id);
        return (e instanceof RcMilitaryEntity m && !m.isRemoved()) ? m : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("HasArena", this.hasArenaData);
        if (this.hasArenaData) {
            tag.putInt("ArenaX", this.arenaCenter.getX());
            tag.putInt("ArenaY", this.arenaCenter.getY());
            tag.putInt("ArenaZ", this.arenaCenter.getZ());
            tag.putInt("ArenaFacing", this.arenaFacing.get3DDataValue());
        }
        for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
            if (this.npcUuids[i] != null) tag.putUUID("Npc" + i, this.npcUuids[i]);
            if (this.vehicleUuids[i] != null) tag.putUUID("Veh" + i, this.vehicleUuids[i]);
            tag.putInt("Patrol" + i, this.patrolIndex[i]);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.hasArenaData = tag.getBoolean("HasArena");
        if (this.hasArenaData) {
            this.arenaCenter = new BlockPos(tag.getInt("ArenaX"), tag.getInt("ArenaY"), tag.getInt("ArenaZ"));
            Direction dir = Direction.from3DDataValue(tag.getInt("ArenaFacing"));
            this.arenaFacing = dir.getAxis().isHorizontal() ? dir : Direction.NORTH;
        }
        for (int i = 0; i < AMBIENT_COMMANDER_COUNT; i++) {
            this.npcUuids[i] = tag.hasUUID("Npc" + i) ? tag.getUUID("Npc" + i) : null;
            this.vehicleUuids[i] = tag.hasUUID("Veh" + i) ? tag.getUUID("Veh" + i) : null;
            this.patrolIndex[i] = tag.getInt("Patrol" + i);
        }
        this.cachedNpcSpots = null;
        this.cachedSpawnPoints = null;
        this.cachedPatrolPoints = null;
    }
}
