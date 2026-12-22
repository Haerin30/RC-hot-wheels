package com.rchotwheels.entity;

import com.rchotwheels.block.TrackBoostPadBlock;
import com.rchotwheels.block.TrackRampBlock;
import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.registry.ModSounds;
import com.rchotwheels.world.ModChunkTickets;
import com.rchotwheels.world.RcServerCameraManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ChunkTrackingView;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class RcCarEntity extends Entity {
    public static final double MAX_CONTROL_RANGE = 2048.0;
    public static final float MAX_NORMAL_SPEED = 0.72F;
    public static final float MAX_BOOST_SPEED = 1.05F;
    public static final float MAX_REVERSE_SPEED = 0.34F;
    public static final float MAX_BOOST_ENERGY = 100.0F;

    private static final EntityDataAccessor<Float> DATA_SPEED =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_STEER_ANGLE =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DRIFT_ANGLE =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_DRIFTING =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BOOSTING =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_BOOST_ENERGY =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_DRIFT_CHARGE =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_AT_RANGE_LIMIT =
            SynchedEntityData.defineId(RcCarEntity.class, EntityDataSerializers.BOOLEAN);

    // Server-side driver inputs & chunk-ticking state
    private float inputThrottle = 0.0F;
    private float inputSteer = 0.0F;
    private boolean inputDrifting = false;
    private boolean inputBoosting = false;
    private int inputTimeoutTicks = 0;
    private @Nullable UUID activeDriverUuid = null;
    private boolean aiRacer = false;
    private boolean raceFrozen = false;
    private boolean inRaceMode = false;
    private int chunkTicketGraceTicks = 0;
    private final Set<ChunkPos> forcedChunks = new HashSet<>();
    private @Nullable ChunkPos lastForcedCenter = null;

    // Server physics state
    private float forwardSpeed = 0.0F;
    private float lateralVelocity = 0.0F;
    private float steerAngle = 0.0F;
    private float driftAngle = 0.0F;
    private float driftCharge = 0.0F;
    private int driftDirection = 0;
    private int miniTurboTicks = 0;
    private int boostPadCooldownTicks = 0;
    private int rampLaunchCooldownTicks = 0;
    private float boostEnergy = MAX_BOOST_ENERGY;
    private int aiStuckTicks = 0;
    private int aiReverseTicks = 0;
    private float aiReverseSteer = 1.0F;
    private boolean wasOnGround = true;

    // Client-side interpolation & animation state
    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private double lerpYRot;
    private double lerpXRot;

    public float wheelSpin = 0.0F;
    public float prevWheelSpin = 0.0F;
    public float prevSteerAngle = 0.0F;
    public float prevDriftAngle = 0.0F;
    public float antennaPitch = 0.0F;
    public float prevAntennaPitch = 0.0F;
    public float antennaRoll = 0.0F;
    public float prevAntennaRoll = 0.0F;
    private float prevClientSpeed = 0.0F;

    public RcCarEntity(EntityType<? extends RcCarEntity> entityType, Level level) {
        super(entityType, level);
        this.blocksBuilding = true;
        this.noCulling = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_SPEED, 0.0F);
        builder.define(DATA_STEER_ANGLE, 0.0F);
        builder.define(DATA_DRIFT_ANGLE, 0.0F);
        builder.define(DATA_DRIFTING, false);
        builder.define(DATA_BOOSTING, false);
        builder.define(DATA_BOOST_ENERGY, MAX_BOOST_ENERGY);
        builder.define(DATA_DRIFT_CHARGE, 0.0F);
        builder.define(DATA_OWNER_UUID, Optional.empty());
        builder.define(DATA_VARIANT, CarVariant.FLAME_RUNNER.getId());
        builder.define(DATA_AT_RANGE_LIMIT, false);
    }

    public CarVariant getVariant() {
        return CarVariant.byId(this.entityData.get(DATA_VARIANT));
    }

    public void setVariant(CarVariant variant) {
        this.entityData.set(DATA_VARIANT, variant.getId());
    }

    public boolean isAtRangeLimit() {
        return this.entityData.get(DATA_AT_RANGE_LIMIT);
    }

    public boolean isAiRacer() {
        return this.aiRacer;
    }

    public void setAiRacer(boolean aiRacer) {
        this.aiRacer = aiRacer;
    }

    public boolean isInRaceMode() {
        return this.inRaceMode;
    }

    public void setInRaceMode(boolean inRaceMode) {
        this.inRaceMode = inRaceMode;
    }

    public void setRaceFrozen(boolean frozen) {
        this.raceFrozen = frozen;
        if (frozen) {
            this.forwardSpeed = 0.0F;
            this.lateralVelocity = 0.0F;
            this.driftAngle = 0.0F;
            this.driftCharge = 0.0F;
            this.miniTurboTicks = 0;
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    public void placeOnStartingGrid(Vec3 pos, float yaw) {
        this.forwardSpeed = 0.0F;
        this.lateralVelocity = 0.0F;
        this.driftAngle = 0.0F;
        this.driftCharge = 0.0F;
        this.miniTurboTicks = 0;
        this.boostEnergy = MAX_BOOST_ENERGY;
        this.entityData.set(DATA_BOOST_ENERGY, MAX_BOOST_ENERGY);
        this.entityData.set(DATA_AT_RANGE_LIMIT, false);
        clearDriverInput();
        this.setDeltaMovement(Vec3.ZERO);
        this.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        if (this.level() instanceof ServerLevel sl) {
            updateChunkTickets(sl, true);
        }
    }

    public void applyAiInput(float throttle, float steer, boolean drifting, boolean boosting) {
        if (this.aiReverseTicks > 0) {
            this.inputThrottle = -0.85F;
            this.inputSteer = this.aiReverseSteer;
            this.inputDrifting = false;
            this.inputBoosting = false;
            this.inputTimeoutTicks = 6;
            this.chunkTicketGraceTicks = 40;
            return;
        }
        this.inputThrottle = Mth.clamp(throttle, -1.0F, 1.0F);
        this.inputSteer = Mth.clamp(steer, -1.0F, 1.0F);
        this.inputDrifting = drifting;
        this.inputBoosting = boosting;
        this.inputTimeoutTicks = 6;
        this.chunkTicketGraceTicks = 40;
    }

    public void applyDriverInput(ServerPlayer driver, float throttle, float steer, boolean drifting, boolean boosting) {
        this.activeDriverUuid = driver.getUUID();
        this.inputThrottle = Mth.clamp(throttle, -1.0F, 1.0F);
        this.inputSteer = Mth.clamp(steer, -1.0F, 1.0F);
        this.inputDrifting = drifting;
        this.inputBoosting = boosting;
        this.inputTimeoutTicks = 8;
        this.chunkTicketGraceTicks = 60;
        // Immediately wake up the car's 3x3 chunk bubble to ENTITY_TICKING if parked outside Simulation Distance!
        if (this.level() instanceof ServerLevel serverLevel) {
            updateChunkTickets(serverLevel, true);
        }
    }

    public void clearDriverInput() {
        this.inputThrottle = 0.0F;
        this.inputSteer = 0.0F;
        this.inputDrifting = false;
        this.inputBoosting = false;
        this.inputTimeoutTicks = 0;
    }

    public void recallToPlayer(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        double horizLen = Math.hypot(look.x, look.z);
        double dirX = horizLen > 0.001 ? look.x / horizLen : -Mth.sin(player.getYRot() * Mth.DEG_TO_RAD);
        double dirZ = horizLen > 0.001 ? look.z / horizLen : Mth.cos(player.getYRot() * Mth.DEG_TO_RAD);

        double tx = player.getX() + dirX * 1.8;
        double ty = player.getY() + 0.15;
        double tz = player.getZ() + dirZ * 1.8;

        this.forwardSpeed = 0.0F;
        this.lateralVelocity = 0.0F;
        this.driftAngle = 0.0F;
        this.driftCharge = 0.0F;
        this.miniTurboTicks = 0;
        clearDriverInput();
        this.setDeltaMovement(Vec3.ZERO);
        this.moveTo(tx, ty, tz, player.getYRot(), 0.0F);
        this.entityData.set(DATA_AT_RANGE_LIMIT, false);

        if (this.level() instanceof ServerLevel serverLevel) {
            updateChunkTickets(serverLevel, true);
            serverLevel.sendParticles(ParticleTypes.PORTAL, tx, ty + 0.25, tz, 18, 0.25, 0.2, 0.25, 0.15);
            serverLevel.playSound(null, tx, ty, tz,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.55F, 1.55F);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (this.level() instanceof ServerLevel serverLevel) {
            releaseAllChunkTickets(serverLevel);
        }
        super.remove(reason);
    }

    @Override
    public float maxUpStep() {
        return 0.6F;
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
        // Always render RC cars across huge arenas regardless of vanilla's tiny-hitbox distance scaling!
        return true;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(getVariant().getLooseCarItem());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.aiRacer) {
            return InteractionResult.PASS;
        }
        ItemStack stack = player.getItemInHand(hand);

        if (stack.getItem() instanceof RcControllerItem) {
            if (!this.level().isClientSide) {
                RcControllerItem.linkCar(stack, this, player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (player.isShiftKeyDown()) {
            if (!this.level().isClientSide) {
                pickupCar(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.aiRacer || this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        if (source.getEntity() instanceof Player player) {
            pickupCar(player);
            return true;
        }
        return false;
    }

    private void pickupCar(Player player) {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7F, 1.3F);
        if (!player.getAbilities().instabuild) {
            ItemStack carStack = new ItemStack(getVariant().getLooseCarItem());
            if (!player.getInventory().add(carStack)) {
                this.spawnAtLocation(carStack);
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
            tickClientInterpolation();
            tickClientVisuals();
        }
    }

    private void tickServerPhysics() {
        CarVariant variant = getVariant();
        float raceSpeedScale = this.inRaceMode ? 0.72F : 1.0F;
        float variantNormalMax = variant.getMaxNormalSpeed() * raceSpeedScale;
        float variantBoostMax = variant.getMaxBoostSpeed() * raceSpeedScale;
        float variantAccel = variant.getAcceleration() * (this.inRaceMode ? 0.80F : 1.0F);
        float variantTurn = variant.getTurnRate();

        if (this.inputTimeoutTicks > 0) {
            this.inputTimeoutTicks--;
            if (this.inputTimeoutTicks == 0) {
                this.inputThrottle = 0.0F;
                this.inputSteer = 0.0F;
                this.inputDrifting = false;
                this.inputBoosting = false;
            }
        }

        // Hold cars cleanly on the starting grid during a 3-2-1 race countdown!
        if (this.raceFrozen) {
            this.forwardSpeed = 0.0F;
            this.lateralVelocity = 0.0F;
            this.driftAngle = 0.0F;
            this.setDeltaMovement(0.0, this.onGround() ? 0.0 : Math.max(this.getDeltaMovement().y - 0.075, -0.5), 0.0);
            this.move(MoverType.SELF, this.getDeltaMovement());
            this.entityData.set(DATA_SPEED, 0.0F);
            this.entityData.set(DATA_DRIFTING, false);
            this.entityData.set(DATA_BOOSTING, false);
            return;
        }

        boolean inWater = this.isInWater();
        boolean grounded = this.onGround();

        float targetSteer = this.inputSteer * 28.0F;
        this.steerAngle = Mth.lerp(0.35F, this.steerAngle, targetSteer);

        if (this.miniTurboTicks > 0) {
            this.miniTurboTicks--;
        }
        if (this.boostPadCooldownTicks > 0) {
            this.boostPadCooldownTicks--;
        }
        if (this.rampLaunchCooldownTicks > 0) {
            this.rampLaunchCooldownTicks--;
        }

        // Detect track / road surface bonuses (low-profile track is at blockPosition, full asphalt road is below!)
        BlockPos feetPos = this.blockPosition();
        BlockState feetState = this.level().getBlockState(feetPos);
        BlockState belowState = this.level().getBlockState(feetPos.below());

        boolean onOrangeTrack = feetState.is(ModBlocks.HOTWHEELS_TRACK.get()) || feetState.is(ModBlocks.TRACK_BOOST_PAD.get());
        boolean onAsphaltRoad = belowState.is(ModBlocks.ASPHALT_ROAD.get()) || feetState.is(ModBlocks.ASPHALT_ROAD.get());
        boolean onBoostPad = feetState.is(ModBlocks.TRACK_BOOST_PAD.get());
        boolean onStuntRamp = feetState.is(ModBlocks.TRACK_RAMP.get());

        // Motorized Hot Wheels Turbo Booster Pad trigger!
        if (onBoostPad && this.boostPadCooldownTicks == 0 && Math.abs(this.forwardSpeed) > 0.08F) {
            this.boostPadCooldownTicks = 12;
            this.miniTurboTicks = Math.max(this.miniTurboTicks, 26);
            this.boostEnergy = Math.min(MAX_BOOST_ENERGY, this.boostEnergy + 30.0F);
            this.forwardSpeed = Math.max(this.forwardSpeed + 0.35F, variantBoostMax * 1.15F);
            // Gently align heading slightly toward booster pad facing if driving roughly along it
            if (feetState.hasProperty(TrackBoostPadBlock.FACING)) {
                float padYaw = feetState.getValue(TrackBoostPadBlock.FACING).toYRot();
                float diff = Mth.wrapDegrees(padYaw - this.getYRot());
                if (Math.abs(diff) < 60.0F) {
                    this.setYRot(Mth.wrapDegrees(this.getYRot() + diff * 0.45F));
                }
            }
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.RC_TURBO_POP.get(), SoundSource.NEUTRAL, 0.72F, 1.08F + this.random.nextFloat() * 0.12F);
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 0.2, this.getZ(),
                        12, 0.25, 0.1, 0.25, 0.06);
            }
        }

        float surfaceSpeedMult = onOrangeTrack ? 1.16F : (onAsphaltRoad ? 1.12F : 1.0F);
        float surfaceDriftChargeMult = onAsphaltRoad ? 1.20F : (onOrangeTrack ? 1.10F : 1.0F);
        float maxSpeedCap = variantBoostMax * surfaceSpeedMult;

        boolean wantsBoost = this.inputBoosting && this.boostEnergy > 1.5F && this.inputThrottle >= 0.0F;
        boolean activelyBoosting = wantsBoost || this.miniTurboTicks > 0;
        if (wantsBoost) {
            this.boostEnergy = Math.max(0.0F, this.boostEnergy - (1.65F * variant.getBoostDrainMultiplier()));
        }

        boolean canDrift = grounded && !inWater && this.forwardSpeed > 0.24F;
        boolean wasDrifting = this.entityData.get(DATA_DRIFTING);
        boolean activelyDrifting = false;

        if (canDrift && this.inputDrifting) {
            if (this.driftDirection == 0 && Math.abs(this.inputSteer) > 0.1F) {
                this.driftDirection = this.inputSteer > 0.0F ? 1 : -1;
            }
            if (this.driftDirection != 0) {
                activelyDrifting = true;
                this.driftCharge = Math.min(1.0F, this.driftCharge + 0.045F * surfaceDriftChargeMult);
                this.boostEnergy = Math.min(MAX_BOOST_ENERGY, this.boostEnergy + 1.15F);
            }
        }

        if (wasDrifting && !activelyDrifting) {
            if (this.driftCharge >= 0.55F) {
                this.miniTurboTicks = this.driftCharge >= 0.95F ? 22 : 13;
                this.forwardSpeed = Math.min(variantBoostMax, this.forwardSpeed + 0.24F);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.RC_TURBO_POP.get(), SoundSource.NEUTRAL, 0.58F, 1.15F + this.driftCharge * 0.15F);
            }
            this.driftCharge = 0.0F;
            this.driftDirection = 0;
        } else if (!activelyDrifting) {
            this.driftCharge = Math.max(0.0F, this.driftCharge - 0.1F);
            this.driftDirection = 0;
        }

        if (!wantsBoost) {
            this.boostEnergy = Math.min(MAX_BOOST_ENERGY, this.boostEnergy + 0.22F);
        }

        float topSpeed = (activelyBoosting ? variantBoostMax : variantNormalMax) * surfaceSpeedMult;
        if (inWater) {
            topSpeed *= 0.45F;
        }

        float accel = activelyBoosting ? (variantAccel * 1.78F) : variantAccel;
        if (!grounded && !inWater) {
            accel *= 0.15F;
        }

        if (this.inputThrottle > 0.01F || activelyBoosting) {
            float throttleAmt = activelyBoosting ? 1.0F : this.inputThrottle;
            if (this.forwardSpeed < 0.0F) {
                this.forwardSpeed += 0.095F;
            } else {
                this.forwardSpeed += accel * throttleAmt;
            }
        } else if (this.inputThrottle < -0.01F) {
            if (this.forwardSpeed > 0.05F) {
                this.forwardSpeed -= 0.085F;
            } else {
                this.forwardSpeed += 0.032F * this.inputThrottle;
            }
        } else {
            float friction = grounded ? 0.92F : 0.985F;
            this.forwardSpeed *= friction;
            if (Math.abs(this.forwardSpeed) < 0.004F) {
                this.forwardSpeed = 0.0F;
            }
        }

        if (activelyDrifting && !activelyBoosting) {
            this.forwardSpeed *= 0.985F;
        }

        if (this.forwardSpeed > topSpeed) {
            this.forwardSpeed = Mth.lerp(0.14F, this.forwardSpeed, topSpeed);
        }
        this.forwardSpeed = Mth.clamp(this.forwardSpeed, -MAX_REVERSE_SPEED, maxSpeedCap * 1.15F);

        float speedFactor = Mth.clamp(Math.abs(this.forwardSpeed) / 0.22F, 0.0F, 1.0F);
        float reverseSign = this.forwardSpeed >= -0.001F ? 1.0F : -1.0F;

        float turnRate;
        if (activelyDrifting) {
            float driftTurnInput = (this.driftDirection * 0.65F) + (this.inputSteer * 0.55F);
            turnRate = driftTurnInput * (variantTurn * 1.14F) * speedFactor;

            float targetDriftSlip = this.driftDirection * 26.0F + this.inputSteer * 8.0F;
            this.driftAngle = Mth.lerp(0.24F, this.driftAngle, targetDriftSlip);

            float targetLateral = -this.driftDirection * this.forwardSpeed * 0.34F;
            this.lateralVelocity = Mth.lerp(0.22F, this.lateralVelocity, targetLateral);
        } else {
            float highSpeedDamp = Mth.lerp(Mth.clamp(Math.abs(this.forwardSpeed) / variantBoostMax, 0.0F, 1.0F), 1.0F, 0.72F);
            turnRate = this.inputSteer * variantTurn * speedFactor * highSpeedDamp * reverseSign;
            if (!grounded) {
                turnRate *= 0.25F;
            }
            this.driftAngle = Mth.lerp(0.25F, this.driftAngle, 0.0F);
            this.lateralVelocity *= grounded ? 0.65F : 0.95F;
        }

        float newYaw = this.getYRot() + turnRate;
        this.setYRot(Mth.wrapDegrees(newYaw));

        float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
        double forwardX = -Mth.sin(yawRad);
        double forwardZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad);
        double rightZ = -Mth.sin(yawRad);

        double vx = forwardX * this.forwardSpeed + rightX * this.lateralVelocity;
        double vz = forwardZ * this.forwardSpeed + rightZ * this.lateralVelocity;

        // Keep a 3x3 ENTITY_TICKING chunk bubble around actively driven/moving cars so
        // Simulation Distance NEVER freezes the car when driving far from the player!
        boolean keepChunksLoaded = this.inputTimeoutTicks > 0 || Math.abs(this.forwardSpeed) > 0.02F;
        if (keepChunksLoaded) {
            this.chunkTicketGraceTicks = Math.max(this.chunkTicketGraceTicks, 40);
        } else if (this.chunkTicketGraceTicks > 0) {
            this.chunkTicketGraceTicks--;
        }

        boolean atRangeEdge = false;
        if (this.level() instanceof ServerLevel serverLevel) {
            boolean enteredNewChunk = !this.chunkPosition().equals(this.lastForcedCenter);
            updateChunkTickets(serverLevel, this.chunkTicketGraceTicks > 0);

            ServerPlayer driver = resolveActiveDriver(serverLevel);
            if (driver != null) {
                boolean usingRcCamera = RcServerCameraManager.getActiveCameraCar(driver) == this;
                if (usingRcCamera) {
                    // Stream terrain chunks & entities live around the RC car as it crosses chunks!
                    if (enteredNewChunk || this.tickCount % 20 == 0) {
                        RcServerCameraManager.refreshPlayerTracking(driver);
                    }
                } else {
                    // In Player View (not RC Camera), keep car inside the player's rendered chunks so it never disappears!
                    double nextX = this.getX() + vx;
                    double nextZ = this.getZ() + vz;
                    double curDistSqr = this.distanceToSqr(driver.getX(), this.getY(), driver.getZ());
                    double nextDistSqr = (nextX - driver.getX()) * (nextX - driver.getX())
                            + (nextZ - driver.getZ()) * (nextZ - driver.getZ());

                    boolean movingFurther = nextDistSqr > curDistSqr;
                    boolean outsideView = !isWithinSafeRenderBounds(driver, nextX, nextZ);
                    if (outsideView) {
                        atRangeEdge = true;
                        if (movingFurther) {
                            double dx = this.getX() - driver.getX();
                            double dz = this.getZ() - driver.getZ();
                            double len = Math.hypot(dx, dz);
                            if (len > 0.001) {
                                double nx = dx / len;
                                double nz = dz / len;
                                double radial = vx * nx + vz * nz;
                                if (radial > 0.0) {
                                    vx -= nx * radial;
                                    vz -= nz * radial;
                                    this.forwardSpeed *= 0.4F;
                                    this.lateralVelocity *= 0.4F;
                                }
                            }
                        }
                    }
                }
            }
        }
        this.entityData.set(DATA_AT_RANGE_LIMIT, atRangeEdge);

        double vy = this.getDeltaMovement().y;
        if (inWater) {
            vy = Math.min(vy + 0.04, 0.08);
            vx *= 0.85;
            vz *= 0.85;
        } else {
            // Hot Wheels Stunt Ramp launch when driving up the ramp at speed!
            if (onStuntRamp && this.rampLaunchCooldownTicks == 0 && this.forwardSpeed > 0.28F && feetState.hasProperty(TrackRampBlock.FACING)) {
                Direction rampDir = feetState.getValue(TrackRampBlock.FACING);
                double dot = forwardX * rampDir.getStepX() + forwardZ * rampDir.getStepZ();
                // Launch once the car reaches the upper half of the ramp facing the jump direction!
                double localProgress = (rampDir.getStepX() != 0)
                        ? (rampDir.getStepX() > 0 ? (this.getX() - feetPos.getX()) : (1.0 - (this.getX() - feetPos.getX())))
                        : (rampDir.getStepZ() > 0 ? (this.getZ() - feetPos.getZ()) : (1.0 - (this.getZ() - feetPos.getZ())));
                if (dot > 0.45 && localProgress > 0.55) {
                    vy = Math.min(0.76, 0.30 + this.forwardSpeed * 0.42);
                    this.rampLaunchCooldownTicks = 14;
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 0.55F, 1.4F);
                    if (this.level() instanceof ServerLevel sl) {
                        sl.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1, this.getZ(),
                                8, 0.2, 0.05, 0.2, 0.05);
                    }
                }
            }
            vy -= 0.075;
            vy = Math.max(vy, -1.5);
        }

        Vec3 prevPos = this.position();
        this.setDeltaMovement(vx, vy, vz);
        this.move(MoverType.SELF, this.getDeltaMovement());

        if (this.horizontalCollision) {
            Vec3 moved = this.position().subtract(prevPos);
            double actualHoriz = Math.hypot(moved.x, moved.z);
            double intendedHoriz = Math.hypot(vx, vz);
            if (intendedHoriz > 0.05 && actualHoriz < intendedHoriz * 0.45) {
                this.forwardSpeed *= 0.45F;
                this.lateralVelocity *= 0.3F;
            }
        }

        // Smart AI unstuck & reverse-out recovery so racing NPCs & AI rivals never get stuck on walls!
        if (this.aiRacer && !this.raceFrozen) {
            if (this.aiReverseTicks > 0) {
                this.aiReverseTicks--;
            } else if (Math.abs(this.inputThrottle) > 0.12F) {
                Vec3 moved = this.position().subtract(prevPos);
                double actualHoriz = Math.hypot(moved.x, moved.z);
                if (this.horizontalCollision || actualHoriz < 0.045) {
                    this.aiStuckTicks++;
                    if (this.aiStuckTicks >= 12) {
                        this.aiStuckTicks = 0;
                        this.aiReverseTicks = 18;
                        this.aiReverseSteer = (this.inputSteer >= 0.0F) ? -0.95F : 0.95F;
                    }
                } else {
                    this.aiStuckTicks = Math.max(0, this.aiStuckTicks - 2);
                }
            }
        }

        float targetPitch = 0.0F;
        if (!this.onGround() && !inWater) {
            targetPitch = Mth.clamp((float) (-this.getDeltaMovement().y * 38.0), -28.0F, 28.0F);
        }
        this.setXRot(Mth.lerp(0.28F, this.getXRot(), targetPitch));

        if (!this.wasOnGround && this.onGround() && vy < -0.25) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.STONE_FALL, SoundSource.NEUTRAL, 0.35F, 1.4F);
        }
        this.wasOnGround = this.onGround();

        // Continuous realistic engine RPM, tire drift screech, and nitro boost audio
        // are driven client-side by RcSoundManager (no more minecart/sand/blaze tick spam!).

        this.entityData.set(DATA_SPEED, this.forwardSpeed);
        this.entityData.set(DATA_STEER_ANGLE, this.steerAngle);
        this.entityData.set(DATA_DRIFT_ANGLE, this.driftAngle);
        this.entityData.set(DATA_DRIFTING, activelyDrifting);
        this.entityData.set(DATA_BOOSTING, activelyBoosting);
        this.entityData.set(DATA_BOOST_ENERGY, this.boostEnergy);
        this.entityData.set(DATA_DRIFT_CHARGE, this.driftCharge);
    }

    private @Nullable ServerPlayer resolveActiveDriver(ServerLevel serverLevel) {
        UUID lookup = this.activeDriverUuid != null ? this.activeDriverUuid : getOwnerUuid();
        if (lookup == null) {
            return null;
        }
        Entity e = serverLevel.getEntity(lookup);
        return (e instanceof ServerPlayer sp && !sp.isRemoved()) ? sp : null;
    }

    private boolean isWithinSafeRenderBounds(ServerPlayer driver, double worldX, double worldZ) {
        ChunkTrackingView view = driver.getChunkTrackingView();
        int cx = BlockPos.containing(worldX, this.getY(), worldZ).getX() >> 4;
        int cz = BlockPos.containing(worldX, this.getY(), worldZ).getZ() >> 4;
        // Require the target chunk (and immediate 1-chunk border toward the edge) to be tracked by the driver's client
        if (!view.contains(cx, cz)) {
            return false;
        }
        // Keep a small 10-block safety cushion inside the outer chunk border so client terrain is always rendered!
        int viewChunks = Math.max(2, Math.min(driver.requestedViewDistance(), driver.server.getPlayerList().getViewDistance()));
        double maxDist = Math.min(MAX_CONTROL_RANGE - 8.0, Math.max(24.0, (viewChunks * 16.0) - 10.0));
        double dx = worldX - driver.getX();
        double dz = worldZ - driver.getZ();
        return (dx * dx + dz * dz) <= (maxDist * maxDist);
    }

    private void updateChunkTickets(ServerLevel serverLevel, boolean shouldHold) {
        if (!shouldHold) {
            releaseAllChunkTickets(serverLevel);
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
                ModChunkTickets.RC_CAR_TICKET_CONTROLLER.forceChunk(serverLevel, this, oldPos.x, oldPos.z, false, true);
            }
        }
        for (ChunkPos newPos : desired) {
            if (!this.forcedChunks.contains(newPos)) {
                ModChunkTickets.RC_CAR_TICKET_CONTROLLER.forceChunk(serverLevel, this, newPos.x, newPos.z, true, true);
            }
        }

        this.forcedChunks.clear();
        this.forcedChunks.addAll(desired);
        this.lastForcedCenter = center;
    }

    private void releaseAllChunkTickets(ServerLevel serverLevel) {
        if (this.forcedChunks.isEmpty()) {
            return;
        }
        for (ChunkPos pos : this.forcedChunks) {
            ModChunkTickets.RC_CAR_TICKET_CONTROLLER.forceChunk(serverLevel, this, pos.x, pos.z, false, true);
        }
        this.forcedChunks.clear();
        this.lastForcedCenter = null;
    }

    private void tickClientInterpolation() {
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
    }

    private void tickClientVisuals() {
        float speed = getSyncedSpeed();
        float steer = getSyncedSteerAngle();
        float drift = getSyncedDriftAngle();

        this.prevWheelSpin = this.wheelSpin;
        this.wheelSpin += speed * 2.4F;

        this.prevSteerAngle = Mth.lerp(0.5F, this.prevSteerAngle, steer);
        this.prevDriftAngle = Mth.lerp(0.5F, this.prevDriftAngle, drift);

        float accel = speed - this.prevClientSpeed;
        this.prevClientSpeed = speed;
        this.prevAntennaPitch = this.antennaPitch;
        this.prevAntennaRoll = this.antennaRoll;

        float targetAntPitch = Mth.clamp(-speed * 0.48F - accel * 3.2F, -0.75F, 0.55F);
        float targetAntRoll = Mth.clamp((-drift * 0.02F) - (steer * 0.008F * Math.abs(speed)), -0.65F, 0.65F);
        this.antennaPitch = Mth.lerp(0.28F, this.antennaPitch, targetAntPitch);
        this.antennaRoll = Mth.lerp(0.28F, this.antennaRoll, targetAntRoll);

        float visualYawRad = (this.getYRot() + drift) * Mth.DEG_TO_RAD;
        double backX = Mth.sin(visualYawRad);
        double backZ = -Mth.cos(visualYawRad);
        double sideX = Mth.cos(visualYawRad);
        double sideZ = Mth.sin(visualYawRad);

        if (isBoosting()) {
            var flameType = getVariant().isLegendary() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
            for (int pipe = -1; pipe <= 1; pipe += 2) {
                double px = this.getX() + backX * 0.52 + sideX * (pipe * 0.14);
                double py = this.getY() + 0.16;
                double pz = this.getZ() + backZ * 0.52 + sideZ * (pipe * 0.14);
                this.level().addParticle(flameType, px, py, pz,
                        backX * 0.12 + (this.random.nextDouble() - 0.5) * 0.03,
                        0.02,
                        backZ * 0.12 + (this.random.nextDouble() - 0.5) * 0.03);
                if (this.tickCount % 2 == 0) {
                    this.level().addParticle(ParticleTypes.SMOKE, px, py, pz,
                            backX * 0.06, 0.03, backZ * 0.06);
                }
            }
        }

        if (isDrifting()) {
            float charge = getDriftCharge();
            for (int wheel = -1; wheel <= 1; wheel += 2) {
                double wx = this.getX() + backX * 0.34 + sideX * (wheel * 0.30);
                double wy = this.getY() + 0.06;
                double wz = this.getZ() + backZ * 0.34 + sideZ * (wheel * 0.30);
                this.level().addParticle(ParticleTypes.SMOKE, wx, wy, wz,
                        (this.random.nextDouble() - 0.5) * 0.05,
                        0.03,
                        (this.random.nextDouble() - 0.5) * 0.05);

                if (charge >= 0.55F) {
                    var spark = charge >= 0.95F ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
                    this.level().addParticle(spark, wx, wy + 0.03, wz,
                            backX * 0.08 + (this.random.nextDouble() - 0.5) * 0.06,
                            0.05 + this.random.nextDouble() * 0.04,
                            backZ * 0.08 + (this.random.nextDouble() - 0.5) * 0.06);
                }
            }
        }
    }

    public float getSyncedSpeed() {
        return this.entityData.get(DATA_SPEED);
    }

    public float getSyncedSteerAngle() {
        return this.entityData.get(DATA_STEER_ANGLE);
    }

    public float getSyncedDriftAngle() {
        return this.entityData.get(DATA_DRIFT_ANGLE);
    }

    public boolean isDrifting() {
        return this.entityData.get(DATA_DRIFTING);
    }

    public boolean isBoosting() {
        return this.entityData.get(DATA_BOOSTING);
    }

    public float getBoostEnergy() {
        return this.entityData.get(DATA_BOOST_ENERGY);
    }

    public float getDriftCharge() {
        return this.entityData.get(DATA_DRIFT_CHARGE);
    }

    public @Nullable UUID getOwnerUuid() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    public void setOwnerUuid(@Nullable UUID uuid) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(uuid));
    }

    public int getDisplayKmh() {
        return Math.round(Math.abs(getSyncedSpeed()) * 118.0F);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            setOwnerUuid(tag.getUUID("Owner"));
        }
        if (tag.contains("BoostEnergy")) {
            this.boostEnergy = Mth.clamp(tag.getFloat("BoostEnergy"), 0.0F, MAX_BOOST_ENERGY);
            this.entityData.set(DATA_BOOST_ENERGY, this.boostEnergy);
        }
        if (tag.contains("Variant")) {
            setVariant(CarVariant.byId(tag.getString("Variant")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID owner = getOwnerUuid();
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putFloat("BoostEnergy", this.boostEnergy);
        tag.putString("Variant", getVariant().getId());
    }
}
