package com.rchotwheels.entity;

import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public class RcCarEntity extends Entity {
    public static final double MAX_CONTROL_RANGE = 96.0;
    public static final float MAX_NORMAL_SPEED = 0.72F;   // blocks/tick (~14.4 b/s)
    public static final float MAX_BOOST_SPEED = 1.05F;    // blocks/tick (~21.0 b/s)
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

    // Server-side driver inputs (with short timeout if controller stops sending)
    private float inputThrottle = 0.0F;
    private float inputSteer = 0.0F;
    private boolean inputDrifting = false;
    private boolean inputBoosting = false;
    private int inputTimeoutTicks = 0;

    // Server physics state
    private float forwardSpeed = 0.0F;
    private float lateralVelocity = 0.0F;
    private float steerAngle = 0.0F;
    private float driftAngle = 0.0F;
    private float driftCharge = 0.0F;
    private int driftDirection = 0; // -1 left, +1 right, 0 none
    private int miniTurboTicks = 0;
    private float boostEnergy = MAX_BOOST_ENERGY;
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
    }

    public void applyDriverInput(float throttle, float steer, boolean drifting, boolean boosting) {
        this.inputThrottle = Mth.clamp(throttle, -1.0F, 1.0F);
        this.inputSteer = Mth.clamp(steer, -1.0F, 1.0F);
        this.inputDrifting = drifting;
        this.inputBoosting = boosting;
        this.inputTimeoutTicks = 6;
    }

    public void clearDriverInput() {
        this.inputThrottle = 0.0F;
        this.inputSteer = 0.0F;
        this.inputDrifting = false;
        this.inputBoosting = false;
        this.inputTimeoutTicks = 0;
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
        return distance < 144.0 * 144.0;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModItems.RC_HOTWHEELS_CAR.get());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // If player is holding the RC controller, pair it to this car!
        if (stack.getItem() instanceof RcControllerItem) {
            if (!this.level().isClientSide) {
                RcControllerItem.linkCar(stack, this, player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // Sneak + Right-Click picks up the car cleanly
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
        if (this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) {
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
            ItemStack carStack = new ItemStack(ModItems.RC_HOTWHEELS_CAR.get());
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
        if (this.inputTimeoutTicks > 0) {
            this.inputTimeoutTicks--;
            if (this.inputTimeoutTicks == 0) {
                this.inputThrottle = 0.0F;
                this.inputSteer = 0.0F;
                this.inputDrifting = false;
                this.inputBoosting = false;
            }
        }

        boolean inWater = this.isInWater();
        boolean grounded = this.onGround();

        // Smooth front-wheel steering angle
        float targetSteer = this.inputSteer * 28.0F;
        this.steerAngle = Mth.lerp(0.35F, this.steerAngle, targetSteer);

        // Mini-turbo countdown (granted upon releasing a charged drift)
        if (this.miniTurboTicks > 0) {
            this.miniTurboTicks--;
        }

        // Determine boosting state
        boolean wantsBoost = this.inputBoosting && this.boostEnergy > 1.5F && this.inputThrottle >= 0.0F;
        boolean activelyBoosting = wantsBoost || this.miniTurboTicks > 0;
        if (wantsBoost) {
            this.boostEnergy = Math.max(0.0F, this.boostEnergy - 1.65F);
        }

        // Determine drifting state
        boolean canDrift = grounded && !inWater && this.forwardSpeed > 0.24F;
        boolean wasDrifting = this.entityData.get(DATA_DRIFTING);
        boolean activelyDrifting = false;

        if (canDrift && this.inputDrifting) {
            if (this.driftDirection == 0 && Math.abs(this.inputSteer) > 0.1F) {
                this.driftDirection = this.inputSteer > 0.0F ? 1 : -1;
            }
            if (this.driftDirection != 0) {
                activelyDrifting = true;
                // Charge drift meter & refill turbo energy!
                this.driftCharge = Math.min(1.0F, this.driftCharge + 0.045F);
                this.boostEnergy = Math.min(MAX_BOOST_ENERGY, this.boostEnergy + 1.15F);
            }
        }

        // Releasing a charged drift triggers a snappy Hot Wheels mini-turbo!
        if (wasDrifting && !activelyDrifting) {
            if (this.driftCharge >= 0.55F) {
                this.miniTurboTicks = this.driftCharge >= 0.95F ? 22 : 13;
                this.forwardSpeed = Math.min(MAX_BOOST_SPEED, this.forwardSpeed + 0.22F);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.NEUTRAL, 0.45F, 1.55F);
            }
            this.driftCharge = 0.0F;
            this.driftDirection = 0;
        } else if (!activelyDrifting) {
            this.driftCharge = Math.max(0.0F, this.driftCharge - 0.1F);
            this.driftDirection = 0;
        }

        // Passive slow boost recharge when not boosting
        if (!wantsBoost) {
            this.boostEnergy = Math.min(MAX_BOOST_ENERGY, this.boostEnergy + 0.22F);
        }

        // Acceleration / braking / drag
        float topSpeed = activelyBoosting ? MAX_BOOST_SPEED : MAX_NORMAL_SPEED;
        if (inWater) {
            topSpeed *= 0.45F;
        }

        float accel = activelyBoosting ? 0.075F : 0.042F;
        if (!grounded && !inWater) {
            accel *= 0.15F; // minor air control
        }

        if (this.inputThrottle > 0.01F || activelyBoosting) {
            float throttleAmt = activelyBoosting ? 1.0F : this.inputThrottle;
            if (this.forwardSpeed < 0.0F) {
                // Strong braking from reverse
                this.forwardSpeed += 0.095F;
            } else {
                this.forwardSpeed += accel * throttleAmt;
            }
        } else if (this.inputThrottle < -0.01F) {
            if (this.forwardSpeed > 0.05F) {
                // Braking from forward
                this.forwardSpeed -= 0.085F;
            } else {
                // Reverse gear
                this.forwardSpeed += 0.032F * this.inputThrottle;
            }
        } else {
            // Natural rolling friction
            float friction = grounded ? 0.92F : 0.985F;
            this.forwardSpeed *= friction;
            if (Math.abs(this.forwardSpeed) < 0.004F) {
                this.forwardSpeed = 0.0F;
            }
        }

        // Slight drift speed scrub unless boosting
        if (activelyDrifting && !activelyBoosting) {
            this.forwardSpeed *= 0.985F;
        }

        // Soft speed cap (allows smooth decay after boost ends)
        if (this.forwardSpeed > topSpeed) {
            this.forwardSpeed = Mth.lerp(0.14F, this.forwardSpeed, topSpeed);
        }
        this.forwardSpeed = Mth.clamp(this.forwardSpeed, -MAX_REVERSE_SPEED, MAX_BOOST_SPEED);

        // Steering & yaw rotation
        float speedFactor = Mth.clamp(Math.abs(this.forwardSpeed) / 0.22F, 0.0F, 1.0F);
        float reverseSign = this.forwardSpeed >= -0.001F ? 1.0F : -1.0F;

        float turnRate;
        if (activelyDrifting) {
            // While drifting, car naturally holds the drift turn and player can tighten or widen the arc!
            float driftTurnInput = (this.driftDirection * 0.65F) + (this.inputSteer * 0.55F);
            turnRate = driftTurnInput * 9.8F * speedFactor;

            float targetDriftSlip = this.driftDirection * 26.0F + this.inputSteer * 8.0F;
            this.driftAngle = Mth.lerp(0.24F, this.driftAngle, targetDriftSlip);

            // Push lateral slide opposite to the turn direction for juicy tail-out drift physics
            float targetLateral = -this.driftDirection * this.forwardSpeed * 0.34F;
            this.lateralVelocity = Mth.lerp(0.22F, this.lateralVelocity, targetLateral);
        } else {
            // Crisp arcade grip steering (slightly gentler at extreme boost speeds so it stays controllable)
            float highSpeedDamp = Mth.lerp(Mth.clamp(Math.abs(this.forwardSpeed) / MAX_BOOST_SPEED, 0.0F, 1.0F), 1.0F, 0.72F);
            turnRate = this.inputSteer * 8.6F * speedFactor * highSpeedDamp * reverseSign;
            if (!grounded) {
                turnRate *= 0.25F;
            }
            this.driftAngle = Mth.lerp(0.25F, this.driftAngle, 0.0F);
            this.lateralVelocity *= grounded ? 0.65F : 0.95F;
        }

        float newYaw = this.getYRot() + turnRate;
        this.setYRot(Mth.wrapDegrees(newYaw));

        // Convert forward + lateral velocities to world X/Z
        float yawRad = this.getYRot() * Mth.DEG_TO_RAD;
        double forwardX = -Mth.sin(yawRad);
        double forwardZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad);
        double rightZ = -Mth.sin(yawRad);

        double vx = forwardX * this.forwardSpeed + rightX * this.lateralVelocity;
        double vz = forwardZ * this.forwardSpeed + rightZ * this.lateralVelocity;

        // Vertical velocity (gravity + water buoyancy)
        double vy = this.getDeltaMovement().y;
        if (inWater) {
            vy = Math.min(vy + 0.04, 0.08);
            vx *= 0.85;
            vz *= 0.85;
        } else {
            vy -= 0.075; // crisp RC gravity for fun jumps!
            vy = Math.max(vy, -1.5);
        }

        Vec3 prevPos = this.position();
        this.setDeltaMovement(vx, vy, vz);
        this.move(MoverType.SELF, this.getDeltaMovement());

        // Wall collision slowdown (preserves sliding along walls instead of instant freeze)
        if (this.horizontalCollision) {
            Vec3 moved = this.position().subtract(prevPos);
            double actualHoriz = Math.hypot(moved.x, moved.z);
            double intendedHoriz = Math.hypot(vx, vz);
            if (intendedHoriz > 0.05 && actualHoriz < intendedHoriz * 0.45) {
                this.forwardSpeed *= 0.45F;
                this.lateralVelocity *= 0.3F;
            }
        }

        // Dynamic pitch: tilt nose up/down when airborne on jumps!
        float targetPitch = 0.0F;
        if (!this.onGround() && !inWater) {
            targetPitch = Mth.clamp((float) (-this.getDeltaMovement().y * 38.0), -28.0F, 28.0F);
        }
        this.setXRot(Mth.lerp(0.28F, this.getXRot(), targetPitch));

        // Landing sound & subtle feedback
        if (!this.wasOnGround && this.onGround() && vy < -0.25) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.STONE_FALL, SoundSource.NEUTRAL, 0.35F, 1.4F);
        }
        this.wasOnGround = this.onGround();

        // Engine & boost audio ticks
        if (activelyBoosting && this.tickCount % 4 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.BLAZE_SHOOT, SoundSource.NEUTRAL, 0.16F, 1.7F + this.random.nextFloat() * 0.25F);
        } else if (activelyDrifting && this.tickCount % 5 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.SAND_STEP, SoundSource.NEUTRAL, 0.35F, 1.55F + this.driftCharge * 0.35F);
        } else if (Math.abs(this.forwardSpeed) > 0.12F && this.tickCount % 6 == 0) {
            float pitch = 0.9F + (Math.abs(this.forwardSpeed) / MAX_BOOST_SPEED) * 1.0F;
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, 0.08F, pitch);
        }

        // Sync state to clients
        this.entityData.set(DATA_SPEED, this.forwardSpeed);
        this.entityData.set(DATA_STEER_ANGLE, this.steerAngle);
        this.entityData.set(DATA_DRIFT_ANGLE, this.driftAngle);
        this.entityData.set(DATA_DRIFTING, activelyDrifting);
        this.entityData.set(DATA_BOOSTING, activelyBoosting);
        this.entityData.set(DATA_BOOST_ENERGY, this.boostEnergy);
        this.entityData.set(DATA_DRIFT_CHARGE, this.driftCharge);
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
        this.wheelSpin += speed * 2.4F; // radians per tick proportional to speed

        this.prevSteerAngle = Mth.lerp(0.5F, this.prevSteerAngle, steer);
        this.prevDriftAngle = Mth.lerp(0.5F, this.prevDriftAngle, drift);

        // Flexible RC antenna whip sway from acceleration and lateral cornering/drifting
        float accel = speed - this.prevClientSpeed;
        this.prevClientSpeed = speed;
        this.prevAntennaPitch = this.antennaPitch;
        this.prevAntennaRoll = this.antennaRoll;

        float targetAntPitch = Mth.clamp(-speed * 0.48F - accel * 3.2F, -0.75F, 0.55F);
        float targetAntRoll = Mth.clamp((-drift * 0.02F) - (steer * 0.008F * Math.abs(speed)), -0.65F, 0.65F);
        this.antennaPitch = Mth.lerp(0.28F, this.antennaPitch, targetAntPitch);
        this.antennaRoll = Mth.lerp(0.28F, this.antennaRoll, targetAntRoll);

        // Spawn juicy drift smoke, drift sparks, and turbo exhaust flame particles!
        float visualYawRad = (this.getYRot() + drift) * Mth.DEG_TO_RAD;
        double backX = Mth.sin(visualYawRad);
        double backZ = -Mth.cos(visualYawRad);
        double sideX = Mth.cos(visualYawRad);
        double sideZ = Mth.sin(visualYawRad);

        if (isBoosting()) {
            for (int pipe = -1; pipe <= 1; pipe += 2) {
                double px = this.getX() + backX * 0.52 + sideX * (pipe * 0.14);
                double py = this.getY() + 0.16;
                double pz = this.getZ() + backZ * 0.52 + sideZ * (pipe * 0.14);
                this.level().addParticle(ParticleTypes.FLAME, px, py, pz,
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

                // Charged drift sparks! (Gold/Flame at tier 1, Soul Fire blue at max charge!)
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

    // --- Accessors ---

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

    /**
     * Scaled speedometer value (approx. 0 - 125 KM/H) for the RC HUD.
     */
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
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID owner = getOwnerUuid();
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putFloat("BoostEnergy", this.boostEnergy);
    }
}
