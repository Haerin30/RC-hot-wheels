package com.rchotwheels.block;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.event.RaceEventManager;
import com.rchotwheels.registry.ModBlockEntities;
import com.rchotwheels.registry.ModEntities;
import com.rchotwheels.registry.ModItems;
import com.rchotwheels.world.ArenaType;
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
 * Stores metadata about the arena this Race Control Podium belongs to
 * (arena center, orientation, and ArenaType), and manages 4 ambient Villager RC Players
 * who hang out trackside holding RC Controllers and driving their miniature RC cars around the circuit!
 */
public class RacePodiumBlockEntity extends BlockEntity {
    public static final String ARENA_PLAYER_TAG = "rchotwheels_arena_player";
    public static final int AMBIENT_PLAYER_COUNT = 4;

    private static final String[] PLAYER_NAMES = {"Alex", "Maya", "Leo", "Chloe"};
    private static final CarVariant[] PLAYER_CARS = {
            CarVariant.FLAME_RUNNER,
            CarVariant.MCLAREN,
            CarVariant.LAMBORGHINI,
            CarVariant.F1_RACER
    };
    private static final float[] PLAYER_SKILLS = {0.60F, 0.65F, 0.62F, 0.68F};
    private static final float[] PLAYER_LANES = {-1.15F, -0.35F, 0.45F, 1.15F};
    private static final double ACTIVE_PLAYER_RADIUS_SQR = 115.0 * 115.0;

    private boolean hasArenaData = false;
    private BlockPos arenaCenter = BlockPos.ZERO;
    private Direction arenaFacing = Direction.NORTH;
    private ArenaType arenaType = ArenaType.GRAND_PRIX;

    private final @Nullable UUID[] villagerUuids = new UUID[AMBIENT_PLAYER_COUNT];
    private final @Nullable UUID[] ambientCarUuids = new UUID[AMBIENT_PLAYER_COUNT];
    private final int[] carNextWaypoint = new int[AMBIENT_PLAYER_COUNT];
    private @Nullable List<Vec3> cachedWaypoints = null;
    private @Nullable List<BlockPos> cachedPlayerSpots = null;
    private int tickCounter = 0;
    private int resumeDelayTicks = 0;

    public RacePodiumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RACE_PODIUM.get(), pos, state);
    }

    public void setArenaData(BlockPos centerGround, Direction facing, ArenaType type) {
        this.hasArenaData = true;
        this.arenaCenter = centerGround.immutable();
        this.arenaFacing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        this.arenaType = type;
        this.cachedWaypoints = null;
        this.cachedPlayerSpots = null;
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
        return getBlockState().hasProperty(RacePodiumBlock.FACING)
                ? getBlockState().getValue(RacePodiumBlock.FACING)
                : Direction.NORTH;
    }

    public @Nullable ArenaType getArenaType() {
        return this.hasArenaData ? this.arenaType : null;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RacePodiumBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || !be.hasArenaData) {
            return;
        }
        be.tickArenaPlayers(serverLevel);
    }

    private void tickArenaPlayers(ServerLevel level) {
        this.tickCounter++;

        // Only simulate ambient villagers & cars when a player is near the arena!
        boolean playerNearby = !level.getPlayers(p ->
                p.distanceToSqr(this.arenaCenter.getX() + 0.5, this.arenaCenter.getY(), this.arenaCenter.getZ() + 0.5) <= ACTIVE_PLAYER_RADIUS_SQR
        ).isEmpty();

        if (!playerNearby) {
            // Stop driving cars when nobody is nearby so they don't keep chunk tickets alive
            if (this.tickCounter % 40 == 0) {
                for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
                    RcCarEntity car = resolveCar(level, i);
                    if (car != null) {
                        car.clearDriverInput();
                    }
                }
            }
            return;
        }

        ensureGeometryCache();
        if (this.cachedWaypoints == null || this.cachedWaypoints.isEmpty() || this.cachedPlayerSpots == null) {
            return;
        }

        boolean officialRaceActive = RaceEventManager.isRaceActiveNear(level, this.arenaCenter);

        // 1. Maintain exactly 4 Villager RC Players hanging out at the arena (checked every 40 ticks)
        if (this.tickCounter % 40 == 5) {
            ensureFourVillagerPlayers(level);
        }

        // 2. If an official race is running, clear ambient cars off the track so they never block racers!
        if (officialRaceActive) {
            cleanupAmbientCars(level);
            this.resumeDelayTicks = 60; // Wait 3s after official race ends before resuming casual play
            // Villagers watch & cheer from the sidelines during the official race!
            if (this.tickCounter % 20 == 0) {
                Vec3 startLine = this.cachedWaypoints.get(0);
                for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
                    Villager v = resolveVillager(level, i);
                    if (v != null) {
                        v.getLookControl().setLookAt(startLine.x, startLine.y + 0.5, startLine.z, 30.0F, 30.0F);
                        if (this.tickCounter % 60 == (i * 15)) {
                            v.swing(InteractionHand.MAIN_HAND);
                        }
                    }
                }
            }
            return;
        }

        if (this.resumeDelayTicks > 0) {
            this.resumeDelayTicks--;
            return;
        }

        // 3. Ensure all 4 ambient RC cars exist on the circuit (checked every 30 ticks)
        if (this.tickCounter % 30 == 10) {
            ensureFourAmbientCars(level);
        }

        // 4. Drive each of the 4 ambient RC cars smoothly around the circuit & animate their villager drivers!
        int wpCount = this.cachedWaypoints.size();
        double wpRadius = (this.arenaType == ArenaType.MEGA_CIRCUIT) ? 7.5 : 5.8;

        for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
            RcCarEntity car = resolveCar(level, i);
            Villager driver = resolveVillager(level, i);

            if (car != null && !car.isRemoved()) {
                int wpIdx = Math.floorMod(this.carNextWaypoint[i], wpCount);
                Vec3 target = this.cachedWaypoints.get(wpIdx);
                driveAmbientCar(car, target, PLAYER_SKILLS[i], PLAYER_LANES[i]);

                double dist = Math.hypot(car.getX() - target.x, car.getZ() - target.z);
                if (dist <= wpRadius) {
                    this.carNextWaypoint[i] = (wpIdx + 1) % wpCount;
                    // Celebratory sparkle from the villager when their car completes a lap!
                    if (this.carNextWaypoint[i] == 0 && driver != null) {
                        driver.swing(InteractionHand.MAIN_HAND);
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                                driver.getX(), driver.getY() + 1.8, driver.getZ(),
                                3, 0.25, 0.2, 0.25, 0.02);
                    }
                }
            }

            // Keep each Villager RC Player holding their controller, watching their car, and near their trackside spot!
            if (driver != null && this.tickCounter % 10 == (i * 2)) {
                if (!(driver.getMainHandItem().getItem() == ModItems.RC_CONTROLLER.get())) {
                    driver.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RC_CONTROLLER.get()));
                }
                if (car != null) {
                    driver.getLookControl().setLookAt(car.getX(), car.getY() + 0.25, car.getZ(), 35.0F, 35.0F);
                    if (this.tickCounter % 50 == (i * 10)) {
                        driver.swing(InteractionHand.MAIN_HAND);
                    }
                }
                if (this.tickCounter % 40 == (i * 10)) {
                    BlockPos home = this.cachedPlayerSpots.get(i);
                    double distSqr = driver.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                    if (distSqr > 16.0 * 16.0) {
                        driver.getNavigation().stop();
                        driver.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
                    } else if (distSqr > 5.0 * 5.0) {
                        driver.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(home, 0.65F, 1));
                        driver.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.65);
                    }
                }
            }
        }
    }

    private void ensureGeometryCache() {
        if (this.cachedWaypoints == null) {
            this.cachedWaypoints = this.arenaType.getRaceWaypoints(this.arenaCenter, this.arenaFacing);
        }
        if (this.cachedPlayerSpots == null) {
            this.cachedPlayerSpots = this.arenaType.getArenaPlayerSpots(this.arenaCenter, this.arenaFacing);
        }
    }

    private void ensureFourVillagerPlayers(ServerLevel level) {
        boolean dirty = false;
        for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
            Villager existing = resolveVillager(level, i);
            if (existing != null) {
                continue;
            }
            BlockPos spot = this.cachedPlayerSpots.get(i);
            if (!level.isLoaded(spot)) {
                continue;
            }
            Villager playerNpc = EntityType.VILLAGER.create(level);
            if (playerNpc == null) {
                continue;
            }
            // Nitwit profession prevents them from claiming RC Stall / Race Podium job sites!
            playerNpc.setVillagerData(playerNpc.getVillagerData().setProfession(VillagerProfession.NITWIT));
            playerNpc.addTag(ARENA_PLAYER_TAG);
            playerNpc.setPersistenceRequired();
            playerNpc.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RC_CONTROLLER.get()));
            playerNpc.setCustomName(Component.literal(PLAYER_NAMES[i] + " (RC Racer)")
                    .withStyle(PLAYER_CARS[i].getRarityColor()));
            playerNpc.setCustomNameVisible(false);
            playerNpc.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, this.arenaFacing.toYRot(), 0.0F);
            level.addFreshEntity(playerNpc);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    playerNpc.getX(), playerNpc.getY() + 1.3, playerNpc.getZ(),
                    6, 0.3, 0.4, 0.3, 0.03);

            this.villagerUuids[i] = playerNpc.getUUID();
            dirty = true;
        }
        if (dirty) {
            setChanged();
        }
    }

    private void ensureFourAmbientCars(ServerLevel level) {
        boolean dirty = false;
        int wpCount = this.cachedWaypoints.size();
        for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
            if (resolveVillager(level, i) == null) {
                continue;
            }
            RcCarEntity existing = resolveCar(level, i);
            if (existing != null) {
                continue;
            }

            // Space the 4 ambient RC cars evenly around the track so they cruise smoothly without piling up!
            int startWp = (i * wpCount) / AMBIENT_PLAYER_COUNT;
            int nextWp = (startWp + 1) % wpCount;
            Vec3 spawnPt = this.cachedWaypoints.get(startWp);
            Vec3 nextPt = this.cachedWaypoints.get(nextWp);

            BlockPos spawnBlock = BlockPos.containing(spawnPt.x, spawnPt.y, spawnPt.z);
            if (!level.isLoaded(spawnBlock)) {
                continue;
            }

            RcCarEntity car = ModEntities.RC_CAR.get().create(level);
            if (car == null) {
                continue;
            }
            double dx = nextPt.x - spawnPt.x;
            double dz = nextPt.z - spawnPt.z;
            float yaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);

            car.setVariant(PLAYER_CARS[i]);
            car.setAiRacer(true);
            car.setInRaceMode(true);
            car.setCustomName(Component.literal(PLAYER_NAMES[i] + "'s RC").withStyle(PLAYER_CARS[i].getRarityColor()));
            car.setCustomNameVisible(false);
            car.placeOnStartingGrid(new Vec3(spawnPt.x, spawnPt.y + 0.1, spawnPt.z), yaw);
            level.addFreshEntity(car);

            this.ambientCarUuids[i] = car.getUUID();
            this.carNextWaypoint[i] = nextWp;
            dirty = true;
        }
        if (dirty) {
            setChanged();
        }
    }

    private static void driveAmbientCar(RcCarEntity car, Vec3 wp, float skill, float laneOffset) {
        double dx = (wp.x + laneOffset) - car.getX();
        double dz = (wp.z + laneOffset) - car.getZ();
        float desiredYaw = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        float yawDiff = Mth.wrapDegrees(desiredYaw - car.getYRot());

        float steer = Mth.clamp(yawDiff / 26.0F, -1.0F, 1.0F);
        boolean drift = Math.abs(yawDiff) > 28.0F && car.getSyncedSpeed() > 0.32F;
        boolean boost = Math.abs(yawDiff) < 10.0F && car.getBoostEnergy() > 65.0F && car.tickCount % 70 < 12;
        float throttle = (Math.abs(yawDiff) > 65.0F) ? 0.50F * skill : skill;

        car.applyAiInput(throttle, steer, drift, boost);
    }

    public void cleanupAmbientCars(ServerLevel level) {
        boolean dirty = false;
        for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
            RcCarEntity car = resolveCar(level, i);
            if (car != null) {
                level.sendParticles(ParticleTypes.POOF, car.getX(), car.getY() + 0.3, car.getZ(),
                        6, 0.2, 0.15, 0.2, 0.03);
                car.discard();
            }
            if (this.ambientCarUuids[i] != null) {
                this.ambientCarUuids[i] = null;
                dirty = true;
            }
        }
        if (dirty) {
            setChanged();
        }
    }

    private @Nullable Villager resolveVillager(ServerLevel level, int index) {
        UUID id = this.villagerUuids[index];
        if (id == null) {
            return null;
        }
        Entity e = level.getEntity(id);
        return (e instanceof Villager v && !v.isRemoved()) ? v : null;
    }

    private @Nullable RcCarEntity resolveCar(ServerLevel level, int index) {
        UUID id = this.ambientCarUuids[index];
        if (id == null) {
            return null;
        }
        Entity e = level.getEntity(id);
        return (e instanceof RcCarEntity c && !c.isRemoved()) ? c : null;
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
            tag.putString("ArenaType", this.arenaType.getId());
        }
        for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
            if (this.villagerUuids[i] != null) {
                tag.putUUID("PlayerNpc" + i, this.villagerUuids[i]);
            }
            if (this.ambientCarUuids[i] != null) {
                tag.putUUID("AmbientCar" + i, this.ambientCarUuids[i]);
            }
            tag.putInt("AmbientWp" + i, this.carNextWaypoint[i]);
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
            this.arenaType = ArenaType.byId(tag.getString("ArenaType"));
        }
        for (int i = 0; i < AMBIENT_PLAYER_COUNT; i++) {
            this.villagerUuids[i] = tag.hasUUID("PlayerNpc" + i) ? tag.getUUID("PlayerNpc" + i) : null;
            this.ambientCarUuids[i] = tag.hasUUID("AmbientCar" + i) ? tag.getUUID("AmbientCar" + i) : null;
            this.carNextWaypoint[i] = tag.getInt("AmbientWp" + i);
        }
        this.cachedWaypoints = null;
        this.cachedPlayerSpots = null;
    }
}
