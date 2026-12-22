package com.rchotwheels.entity;

import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.registry.ModSounds;
import com.rchotwheels.world.ModChunkTickets;
import com.rchotwheels.world.RcServerCameraManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Miniature RC Military Vehicle (Main Battle Tank or Radar SPAA) with 4 Lives (8 half-life armor pips),
 * tank-pivot tracked steering, turret aiming, cannon/autocannon firing, and Battle Arena integration!
 */
public class RcMilitaryEntity extends Entity {
    public static final int MAX_LIVES = 4;
    public static final int MAX_ARMOR_PIPS = MAX_LIVES * 2; // 8 pips = 4 full lives
    public static final double MAX_CONTROL_RANGE = 2048.0;

    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TURRET_YAW =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_ARMOR_PIPS =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RELOAD_TICKS =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_RECOIL_TICKS =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BOOSTING =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(RcMilitaryEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private float inputThrottle = 0.0F;
    private float inputSteer = 0.0F;
    private boolean inputFiring = false;
    private boolean inputBoosting = false;
    private int inputTimeoutTicks = 0;

    private float forwardSpeed = 0.0F;
    private float turretYaw = 0.0F;
    private float desiredDriverTurretYaw = 0.0F;
    private boolean hasDriverTurretTarget = false;
    private int reloadCooldown = 0;
    private int hitInvulnTicks = 0;
    private int knockoutRepairTicks = 0;
    private int aiStuckTicks = 0;
    private int aiReverseTicks = 0;
    private float aiReverseSteer = 1.0F;
    private long lastDamagedGameTime = 0L;
    private boolean battleFrozen = false;
    private boolean inOfficialBattle = false;
    private boolean aiControlled = false;
    private @Nullable UUID lastHitByVehicleUuid = null;
    private @Nullable UUID activeDriverUuid = null;

    // Client interpolation & animation
    private int lerpSteps = 0;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot, lerpXRot;
    public float treadScroll = 0.0F;
    public float prevTreadScroll = 0.0F;
    public float radarSpin = 0.0F;
    public float prevRadarSpin = 0.0F;
    public float prevTurretYaw = 0.0F;

    private final Set<ChunkPos> forcedChunks = new HashSet<>();
    private @Nullable ChunkPos lastForcedCenter = null;
    private int chunkTicketGraceTicks = 0;

    public RcMilitaryEntity(EntityType<? extends RcMilitaryEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.noCulling = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_VARIANT, MilitaryVariant.ABRAMS_TANK.getId());
        builder.define(DATA_SPEED, 0.0F);
        builder.define(DATA_TURRET_YAW, 0.0F);
        builder.define(DATA_ARMOR_PIPS, MAX_ARMOR_PIPS);
        builder.define(DATA_RELOAD_TICKS, 0);
        builder.define(DATA_RECOIL_TICKS, 0);
        builder.define(DATA_BOOSTING, false);
        builder.define(DATA_OWNER_UUID, Optional.empty());
    }

    public MilitaryVariant getVariant() {
        return MilitaryVariant.byId(this.entityData.get(DATA_VARIANT));
    }

    public void setVariant(MilitaryVariant variant) {
        this.entityData.set(DATA_VARIANT, variant.getId());
    }

    public void setOwnerUuid(@Nullable UUID owner) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(owner));
    }

    public @Nullable UUID getOwnerUuid() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    public boolean isAiControlled() {
        return this.aiControlled;
    }

    public void setAiControlled(boolean ai) {
        this.aiControlled = ai;
    }

    public void setBattleFrozen(boolean frozen) {
        this.battleFrozen = frozen;
        if (frozen) {
            this.forwardSpeed = 0.0F;
            clearDriverInput();
        }
    }

    public void setInOfficialBattle(boolean inBattle) {
        this.inOfficialBattle = inBattle;
    }

    public int getArmorPips() {
        return this.entityData.get(DATA_ARMOR_PIPS);
    }

    /**
     * Full lives remaining (0..4, ceiling of half-life pips so 1 pip = last half-life still alive).
     */
    public int getLivesRemaining() {
        int pips = getArmorPips();
        return (pips + 1) / 2;
    }

    public boolean isKnockedOut() {
        return getArmorPips() <= 0;
    }

    public int getReloadTicks() {
        return this.entityData.get(DATA_RELOAD_TICKS);
    }

    public int getRecoilTicks() {
        return this.entityData.get(DATA_RECOIL_TICKS);
    }

    public float getSyncedSpeed() {
        return this.entityData.get(DATA_SPEED);
    }

    public float getTurretYaw() {
        return this.entityData.get(DATA_TURRET_YAW);
    }

    public boolean isBoosting() {
        return this.entityData.get(DATA_BOOSTING);
    }

    public long getLastDamagedGameTime() {
        return this.lastDamagedGameTime;
    }

    public boolean isAiReversingOut() {
        return this.aiReverseTicks > 0;
    }

    public void triggerAiReverse(int ticks, float steerDir) {
        this.aiReverseTicks = Math.max(this.aiReverseTicks, ticks);
        this.aiReverseSteer = steerDir;
        this.aiStuckTicks = 0;
    }

    public boolean hasClearShotTo(Entity target) {
        Vec3 from = this.position().add(0.0, 0.52, 0.0);
        Vec3 to = target.position().add(0.0, 0.42, 0.0);
        return this.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    public void resetToFullLives() {
        this.entityData.set(DATA_ARMOR_PIPS, MAX_ARMOR_PIPS);
        this.reloadCooldown = 0;
        this.hitInvulnTicks = 0;
        this.knockoutRepairTicks = 0;
        this.lastHitByVehicleUuid = null;
        this.entityData.set(DATA_RELOAD_TICKS, 0);
        this.entityData.set(DATA_RECOIL_TICKS, 0);
    }

    public void placeOnBattleSpawn(Vec3 pos, float yaw) {
        this.forwardSpeed = 0.0F;
        this.turretYaw = yaw;
        this.entityData.set(DATA_TURRET_YAW, yaw);
        resetToFullLives();
        clearDriverInput();
        this.setDeltaMovement(Vec3.ZERO);
        this.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        if (this.level() instanceof ServerLevel sl) {
            updateChunkTickets(sl, true);
        }
    }

    public void applyDriverInput(ServerPlayer driver, float throttle, float steer, boolean firing, boolean boosting, float turretYawAim) {
        this.activeDriverUuid = driver.getUUID();
        this.inputThrottle = Mth.clamp(throttle, -1.0F, 1.0F);
        this.inputSteer = Mth.clamp(steer, -1.0F, 1.0F);
        this.inputFiring = firing;
        this.inputBoosting = boosting;
        this.desiredDriverTurretYaw = Mth.wrapDegrees(turretYawAim);
        this.hasDriverTurretTarget = true;
        this.inputTimeoutTicks = 8;
        this.chunkTicketGraceTicks = 60;
        if (this.level() instanceof ServerLevel sl) {
            updateChunkTickets(sl, true);
        }
    }

    public void applyAiInput(float throttle, float steer, float desiredTurretYaw, boolean firing, boolean boosting) {
        this.turretYaw = Mth.rotLerp(0.28F, this.turretYaw, desiredTurretYaw);
        if (this.aiReverseTicks > 0) {
            this.inputThrottle = -0.88F;
            this.inputSteer = this.aiReverseSteer;
            this.inputFiring = firing;
            this.inputBoosting = false;
            this.inputTimeoutTicks = 6;
            this.chunkTicketGraceTicks = 30;
            return;
        }
        this.inputThrottle = Mth.clamp(throttle, -1.0F, 1.0F);
        this.inputSteer = Mth.clamp(steer, -1.0F, 1.0F);
        this.inputFiring = firing;
        this.inputBoosting = boosting;
        this.inputTimeoutTicks = 6;
        this.chunkTicketGraceTicks = 30;
    }

    public void clearDriverInput() {
        this.inputThrottle = 0.0F;
        this.inputSteer = 0.0F;
        this.inputFiring = false;
        this.inputBoosting = false;
        this.inputTimeoutTicks = 0;
    }

    public @Nullable UUID getLastHitByVehicleUuid() {
        return this.lastHitByVehicleUuid;
    }

    public void applyShellHit(@Nullable UUID attackerUuid, int pipsDamage) {
        if (this.level().isClientSide || isKnockedOut() || this.hitInvulnTicks > 0 || this.battleFrozen) {
            return;
        }
        this.hitInvulnTicks = 6;
        this.lastHitByVehicleUuid = attackerUuid;
        this.lastDamagedGameTime = this.level().getGameTime();
        int nextPips = Math.max(0, getArmorPips() - Math.max(1, pipsDamage));
        this.entityData.set(DATA_ARMOR_PIPS, nextPips);

        if (this.level() instanceof ServerLevel sl) {
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.55F, 1.55F);
            sl.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 0.45, this.getZ(),
                    10, 0.3, 0.2, 0.3, 0.12);

            if (nextPips <= 0) {
                // Dramatic miniature vehicle knockout explosion (no block griefing!)
                this.forwardSpeed = 0.0F;
                clearDriverInput();
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.4, this.getZ(),
                        1, 0.0, 0.0, 0.0, 0.0);
                sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY() + 0.5, this.getZ(),
                        14, 0.35, 0.25, 0.35, 0.04);
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 1.0F, 1.15F);

                if (!this.inOfficialBattle) {
                    this.knockoutRepairTicks = 80; // Auto-repair in 4s during free-roam or ambient NPC battle
                }
            }
        }
    }

    public void recallToPlayer(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        double horizLen = Math.hypot(look.x, look.z);
        double dirX = horizLen > 0.001 ? look.x / horizLen : -Mth.sin(player.getYRot() * Mth.DEG_TO_RAD);
        double dirZ = horizLen > 0.001 ? look.z / horizLen : Mth.cos(player.getYRot() * Mth.DEG_TO_RAD);

        double tx = player.getX() + dirX * 2.0;
        double ty = player.getY() + 0.15;
        double tz = player.getZ() + dirZ * 2.0;

        this.forwardSpeed = 0.0F;
        clearDriverInput();
        if (!this.inOfficialBattle && isKnockedOut()) {
            resetToFullLives();
        }
        this.setDeltaMovement(Vec3.ZERO);
        this.moveTo(tx, ty, tz, player.getYRot(), 0.0F);
        this.turretYaw = player.getYRot();
        this.entityData.set(DATA_TURRET_YAW, this.turretYaw);

        if (this.level() instanceof ServerLevel sl) {
            updateChunkTickets(sl, true);
            sl.sendParticles(ParticleTypes.PORTAL, tx, ty + 0.3, tz, 18, 0.3, 0.2, 0.3, 0.12);
            sl.playSound(null, tx, ty, tz, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55F, 1.4F);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel sl) {
            releaseAllChunkTickets(sl);
        }
        super.remove(reason);
    }

    @Override
    public float maxUpStep() {
        return 0.65F;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(getVariant().getVehicleItem());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.aiControlled) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof RcControllerItem) {
            if (!this.level().isClientSide) {
                RcControllerItem.linkEntity(stack, this, player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (player.isShiftKeyDown()) {
            if (!this.level().isClientSide) {
                pickupVehicle(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.aiControlled || this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        if (source.getEntity() instanceof Player player) {
            pickupVehicle(player);
            return true;
        }
        return false;
    }

    private void pickupVehicle(Player player) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7F, 1.2F);
        if (!player.getAbilities().instabuild) {
            ItemStack item = new ItemStack(getVariant().getVehicleItem());
            if (!player.getInventory().add(item)) {
                this.spawnAtLocation(item);
            }
        }
        this.discard();
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpXRot = xRot;
        this.lerpSteps = Math.max(steps, 2);
    }

    @Override
    public void tick() {
        super.tick();
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();

        if (!this.level().isClientSide) {
            tickServerPhysics();
        } else {
            tickClientVisuals();
        }
    }

    private void tickServerPhysics() {
        MilitaryVariant variant = getVariant();

        if (this.hitInvulnTicks > 0) {
            this.hitInvulnTicks--;
        }
        if (this.reloadCooldown > 0) {
            this.reloadCooldown--;
        }
        int recoil = this.entityData.get(DATA_RECOIL_TICKS);
        if (recoil > 0) {
            this.entityData.set(DATA_RECOIL_TICKS, recoil - 1);
        }

        if (this.inputTimeoutTicks > 0) {
            this.inputTimeoutTicks--;
            if (this.inputTimeoutTicks == 0) {
                clearDriverInput();
            }
        }

        // Handle knocked-out state
        if (isKnockedOut()) {
            this.forwardSpeed *= 0.8F;
            this.setDeltaMovement(0.0, this.onGround() ? 0.0 : Math.max(this.getDeltaMovement().y - 0.08, -0.6), 0.0);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.entityData.set(DATA_SPEED, 0.0F);
            this.entityData.set(DATA_BOOSTING, false);
            this.entityData.set(DATA_RELOAD_TICKS, 0);

            if (this.level() instanceof ServerLevel sl && this.tickCount % 6 == 0) {
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.5, this.getZ(),
                        2, 0.2, 0.15, 0.2, 0.02);
            }

            if (!this.inOfficialBattle && this.knockoutRepairTicks > 0) {
                this.knockoutRepairTicks--;
                if (this.knockoutRepairTicks == 0) {
                    resetToFullLives();
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 0.5, this.getZ(),
                                10, 0.35, 0.25, 0.35, 0.04);
                        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                                SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.6F, 1.35F);
                    }
                }
            }
            return;
        }

        if (this.battleFrozen) {
            this.forwardSpeed = 0.0F;
            if (!this.aiControlled && this.hasDriverTurretTarget) {
                this.turretYaw = Mth.rotLerp(0.32F, this.turretYaw, this.desiredDriverTurretYaw);
                this.entityData.set(DATA_TURRET_YAW, this.turretYaw);
            }
            this.setDeltaMovement(0.0, this.onGround() ? 0.0 : Math.max(this.getDeltaMovement().y - 0.08, -0.6), 0.0);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.entityData.set(DATA_SPEED, 0.0F);
            this.entityData.set(DATA_BOOSTING, false);
            return;
        }

        boolean grounded = this.onGround();
        boolean inWater = this.isInWater();

        // Tank-style hull steering (can pivot cleanly even at 0 speed!)
        float pivotRate = variant.getTurnRate() * (Math.abs(this.forwardSpeed) < 0.06F ? 0.82F : 1.0F);
        float reverseSign = this.forwardSpeed < -0.04F ? -1.0F : 1.0F;
        float yawDelta = this.inputSteer * pivotRate * reverseSign;
        this.setYRot(Mth.wrapDegrees(this.getYRot() + yawDelta));

        // Player-driven vehicles smoothly rotate their turret toward the player's independent mouse aim!
        if (!this.aiControlled && this.hasDriverTurretTarget) {
            this.turretYaw = Mth.rotLerp(0.32F, this.turretYaw, this.desiredDriverTurretYaw);
        }

        // Throttle & boost movement
        float topSpeed = (this.inputBoosting ? variant.getMaxBoostSpeed() : variant.getMaxNormalSpeed());
        if (inWater) topSpeed *= 0.45F;
        float accel = variant.getAcceleration() * (this.inputBoosting ? 1.45F : 1.0F);

        if (this.inputThrottle > 0.01F) {
            this.forwardSpeed += accel * this.inputThrottle;
        } else if (this.inputThrottle < -0.01F) {
            this.forwardSpeed += accel * 0.85F * this.inputThrottle;
        } else {
            this.forwardSpeed *= grounded ? 0.84F : 0.96F;
            if (Math.abs(this.forwardSpeed) < 0.005F) {
                this.forwardSpeed = 0.0F;
            }
        }
        this.forwardSpeed = Mth.clamp(this.forwardSpeed, -variant.getMaxNormalSpeed() * 0.65F, topSpeed);

        float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
        double vx = -Mth.sin(yawRad) * this.forwardSpeed;
        double vz = Mth.cos(yawRad) * this.forwardSpeed;
        double vy = inWater ? Math.min(this.getDeltaMovement().y + 0.04, 0.06) : Math.max(this.getDeltaMovement().y - 0.08, -1.2);

        Vec3 prevPos = this.position();
        this.setDeltaMovement(vx, vy, vz);
        this.move(MoverType.SELF, this.getDeltaMovement());

        // Smart AI stuck detection & reverse-out recovery for Tanks & SPAAs!
        if (this.aiControlled && !this.battleFrozen) {
            if (this.aiReverseTicks > 0) {
                this.aiReverseTicks--;
            } else if (Math.abs(this.inputThrottle) > 0.12F) {
                Vec3 moved = this.position().subtract(prevPos);
                double actualHoriz = Math.hypot(moved.x, moved.z);
                if (this.horizontalCollision || actualHoriz < 0.032) {
                    this.aiStuckTicks++;
                    if (this.aiStuckTicks >= 11) {
                        this.aiStuckTicks = 0;
                        this.aiReverseTicks = 22;
                        this.aiReverseSteer = (this.random.nextBoolean() ? 0.95F : -0.95F);
                    }
                } else {
                    this.aiStuckTicks = Math.max(0, this.aiStuckTicks - 2);
                }
            }
        }

        // Firing Tank Cannon / SPAA Autocannon!
        if (this.inputFiring && this.reloadCooldown <= 0 && this.level() instanceof ServerLevel sl) {
            fireWeapon(sl, variant);
        }

        // Maintain chunk tickets & RC Follow Camera tracking
        boolean keepLoaded = this.inputTimeoutTicks > 0 || Math.abs(this.forwardSpeed) > 0.02F;
        if (keepLoaded) {
            this.chunkTicketGraceTicks = Math.max(this.chunkTicketGraceTicks, 35);
        } else if (this.chunkTicketGraceTicks > 0) {
            this.chunkTicketGraceTicks--;
        }
        if (this.level() instanceof ServerLevel sl) {
            boolean enteredNewChunk = !this.chunkPosition().equals(this.lastForcedCenter);
            updateChunkTickets(sl, this.chunkTicketGraceTicks > 0);
            if (this.activeDriverUuid != null) {
                Entity d = sl.getEntity(this.activeDriverUuid);
                if (d instanceof ServerPlayer sp && RcServerCameraManager.getActiveCameraEntity(sp) == this) {
                    if (enteredNewChunk || this.tickCount % 20 == 0) {
                        RcServerCameraManager.refreshPlayerTracking(sp);
                    }
                }
            }
        }

        this.entityData.set(DATA_SPEED, this.forwardSpeed);
        this.entityData.set(DATA_TURRET_YAW, this.turretYaw);
        this.entityData.set(DATA_RELOAD_TICKS, this.reloadCooldown);
        this.entityData.set(DATA_BOOSTING, this.inputBoosting && Math.abs(this.forwardSpeed) > 0.05F);
    }

    private void fireWeapon(ServerLevel sl, MilitaryVariant variant) {
        this.reloadCooldown = variant.getReloadTicks();
        this.entityData.set(DATA_RECOIL_TICKS, variant.isSpaa() ? 3 : 7);

        float aimRad = this.turretYaw * Mth.DEG_TO_RAD;
        double dirX = -Mth.sin(aimRad);
        double dirZ = Mth.cos(aimRad);
        double rightX = -Mth.cos(aimRad);
        double rightZ = -Mth.sin(aimRad);

        if (variant.isSpaa()) {
            // Alternate left/right barrels on Twin/Quad SPAA with crisp AA tracers!
            double barrelSide = ((this.tickCount / Math.max(1, variant.getReloadTicks())) % 2 == 0) ? -0.18 : 0.18;
            Vec3 muzzle = new Vec3(
                    this.getX() + dirX * 0.72 + rightX * barrelSide,
                    this.getY() + 0.56,
                    this.getZ() + dirZ * 0.72 + rightZ * barrelSide
            );
            double spreadX = (this.random.nextDouble() - 0.5) * 0.04;
            double spreadZ = (this.random.nextDouble() - 0.5) * 0.04;
            Vec3 vel = new Vec3(dirX * variant.getProjectileSpeed() + spreadX, 0.03, dirZ * variant.getProjectileSpeed() + spreadZ);
            sl.addFreshEntity(RcShellEntity.create(sl, this, muzzle, vel));

            sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 3, 0.05, 0.05, 0.05, 0.04);
            sl.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                    ModSounds.RC_TURBO_POP.get(), SoundSource.NEUTRAL, 0.55F, 1.65F + this.random.nextFloat() * 0.15F);
        } else {
            // Heavy Tank Main Cannon blast + physical recoil kick!
            Vec3 muzzle = new Vec3(
                    this.getX() + dirX * 0.92,
                    this.getY() + 0.50,
                    this.getZ() + dirZ * 0.92
            );
            Vec3 vel = new Vec3(dirX * variant.getProjectileSpeed(), 0.055, dirZ * variant.getProjectileSpeed());
            sl.addFreshEntity(RcShellEntity.create(sl, this, muzzle, vel));

            // Light recoil kickback
            this.forwardSpeed = Math.max(-0.25F, this.forwardSpeed - 0.06F);

            sl.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 9, 0.12, 0.1, 0.12, 0.08);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, muzzle.x, muzzle.y, muzzle.z, 5, 0.15, 0.1, 0.15, 0.03);
            sl.playSound(null, muzzle.x, muzzle.y, muzzle.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.72F, 1.55F);
        }
    }

    private void tickClientVisuals() {
        if (this.lerpSteps > 0) {
            double nx = this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps;
            double ny = this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps;
            double nz = this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps;
            double dYaw = Mth.wrapDegrees(this.lerpYRot - (double) this.getYRot());
            float nyRot = (float) ((double) this.getYRot() + dYaw / (double) this.lerpSteps);
            float nxRot = (float) ((double) this.getXRot() + (this.lerpXRot - (double) this.getXRot()) / (double) this.lerpSteps);
            this.lerpSteps--;
            this.setPos(nx, ny, nz);
            this.setRot(nyRot, nxRot);
        }

        this.prevTreadScroll = this.treadScroll;
        this.treadScroll += getSyncedSpeed() * 1.8F;
        this.prevRadarSpin = this.radarSpin;
        if (!isKnockedOut()) {
            this.radarSpin += 0.24F;
        }
        this.prevTurretYaw = Mth.rotLerp(0.45F, this.prevTurretYaw, getTurretYaw());

        // Exhaust diesel smoke puff when driving
        if (!isKnockedOut() && Math.abs(getSyncedSpeed()) > 0.08F && this.tickCount % 4 == 0) {
            float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
            double bx = this.getX() + Mth.sin(yawRad) * 0.58;
            double bz = this.getZ() - Mth.cos(yawRad) * 0.58;
            this.level().addParticle(ParticleTypes.SMOKE, bx, this.getY() + 0.28, bz, 0.0, 0.02, 0.0);
        }
    }

    private void updateChunkTickets(ServerLevel sl, boolean shouldHold) {
        if (!shouldHold) {
            releaseAllChunkTickets(sl);
            return;
        }
        ChunkPos center = this.chunkPosition();
        if (center.equals(this.lastForcedCenter) && !this.forcedChunks.isEmpty()) {
            return;
        }
        Set<ChunkPos> desired = new HashSet<>(9);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                desired.add(new ChunkPos(center.x + dx, center.z + dz));
            }
        }
        for (ChunkPos oldPos : this.forcedChunks) {
            if (!desired.contains(oldPos)) {
                ModChunkTickets.RC_CAR_TICKET_CONTROLLER.forceChunk(sl, this, oldPos.x, oldPos.z, false, true);
            }
        }
        for (ChunkPos newPos : desired) {
            if (!this.forcedChunks.contains(newPos)) {
                ModChunkTickets.RC_CAR_TICKET_CONTROLLER.forceChunk(sl, this, newPos.x, newPos.z, true, true);
            }
        }
        this.forcedChunks.clear();
        this.forcedChunks.addAll(desired);
        this.lastForcedCenter = center;
    }

    private void releaseAllChunkTickets(ServerLevel sl) {
        if (this.forcedChunks.isEmpty()) {
            return;
        }
        for (ChunkPos pos : this.forcedChunks) {
            ModChunkTickets.RC_CAR_TICKET_CONTROLLER.forceChunk(sl, this, pos.x, pos.z, false, true);
        }
        this.forcedChunks.clear();
        this.lastForcedCenter = null;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setVariant(MilitaryVariant.byId(tag.getString("Variant")));
        this.entityData.set(DATA_ARMOR_PIPS, tag.contains("ArmorPips") ? Mth.clamp(tag.getInt("ArmorPips"), 0, MAX_ARMOR_PIPS) : MAX_ARMOR_PIPS);
        this.turretYaw = tag.getFloat("TurretYaw");
        this.entityData.set(DATA_TURRET_YAW, this.turretYaw);
        this.aiControlled = tag.getBoolean("AiControlled");
        if (tag.hasUUID("Owner")) {
            setOwnerUuid(tag.getUUID("Owner"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("Variant", getVariant().getId());
        tag.putInt("ArmorPips", getArmorPips());
        tag.putFloat("TurretYaw", this.turretYaw);
        tag.putBoolean("AiControlled", this.aiControlled);
        UUID owner = getOwnerUuid();
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
    }
}
