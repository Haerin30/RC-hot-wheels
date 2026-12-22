package com.rchotwheels.entity;

import com.rchotwheels.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Miniature Tank AP Explosive Shell or Rapid SPAA Anti-Air Tracer Round fired by RC Military vehicles!
 * Deals clean 4-life combat damage to opposing RC Military vehicles (and hostile monsters) with ZERO block destruction.
 */
public class RcShellEntity extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_IS_SPAA =
            SynchedEntityData.defineId(RcShellEntity.class, EntityDataSerializers.BOOLEAN);

    private @Nullable UUID shooterVehicleUuid = null;
    private int damagePips = 2;
    private float splashRadius = 1.35F;
    private int ageTicks = 0;

    public RcShellEntity(EntityType<? extends RcShellEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public static RcShellEntity create(ServerLevel level, RcMilitaryEntity shooter, Vec3 muzzlePos, Vec3 velocity) {
        RcShellEntity shell = new RcShellEntity(ModEntities.RC_SHELL.get(), level);
        shell.shooterVehicleUuid = shooter.getUUID();
        shell.damagePips = shooter.getVariant().getDamagePips();
        shell.splashRadius = shooter.getVariant().getSplashRadius();
        shell.entityData.set(DATA_IS_SPAA, shooter.getVariant().isSpaa());
        shell.setPos(muzzlePos.x, muzzlePos.y, muzzlePos.z);
        shell.setDeltaMovement(velocity);
        return shell;
    }

    public boolean isSpaaRound() {
        return this.entityData.get(DATA_IS_SPAA);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_IS_SPAA, false);
    }

    @Override
    public void tick() {
        super.tick();
        this.ageTicks++;
        if (this.ageTicks > 55) {
            this.discard();
            return;
        }

        Vec3 pos = this.position();
        Vec3 vel = this.getDeltaMovement();
        Vec3 next = pos.add(vel);

        if (this.level().isClientSide) {
            // Crisp tracer & smoke trail!
            if (isSpaaRound()) {
                this.level().addParticle(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
            } else {
                this.level().addParticle(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 0.0, 0.01, 0.0);
                if (this.ageTicks % 2 == 0) {
                    this.level().addParticle(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 0.0, 0.0, 0.0);
                }
            }
            this.setPos(next.x, next.y, next.z);
            this.setDeltaMovement(vel.x, vel.y - (isSpaaRound() ? 0.008 : 0.022), vel.z);
            return;
        }

        // 1. Check direct entity hits along flight segment
        AABB sweep = this.getBoundingBox().expandTowards(vel).inflate(0.35);
        List<RcMilitaryEntity> hitVehicles = this.level().getEntitiesOfClass(RcMilitaryEntity.class, sweep,
                v -> !v.isRemoved() && !v.isKnockedOut() && !v.getUUID().equals(this.shooterVehicleUuid));
        for (RcMilitaryEntity target : hitVehicles) {
            if (target.getBoundingBox().inflate(0.35).clip(pos, next).isPresent()
                    || target.getBoundingBox().inflate(0.35).contains(pos)) {
                detonate(target.position().add(0.0, 0.35, 0.0), target);
                return;
            }
        }

        // Also allow shooting hostile monsters (like zombies!) with your RC Tank/SPAA!
        List<Monster> hitMonsters = this.level().getEntitiesOfClass(Monster.class, sweep,
                m -> m.isAlive() && !m.isRemoved());
        for (Monster monster : hitMonsters) {
            if (monster.getBoundingBox().inflate(0.25).clip(pos, next).isPresent()) {
                monster.hurt(this.damageSources().explosion(this, null), isSpaaRound() ? 4.0F : 9.0F);
                detonate(monster.position().add(0.0, 0.9, 0.0), null);
                return;
            }
        }

        // 2. Check block impact
        BlockHitResult blockHit = this.level().clip(new ClipContext(
                pos, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            detonate(blockHit.getLocation(), null);
            return;
        }

        // Advance with light ballistic arc
        this.setPos(next.x, next.y, next.z);
        this.setDeltaMovement(vel.x, vel.y - (isSpaaRound() ? 0.008 : 0.022), vel.z);
    }

    private void detonate(Vec3 impactPos, @Nullable RcMilitaryEntity directTarget) {
        if (!(this.level() instanceof ServerLevel sl)) {
            this.discard();
            return;
        }

        boolean spaa = isSpaaRound();
        if (directTarget != null) {
            directTarget.applyShellHit(this.shooterVehicleUuid, this.damagePips);
        }

        // Splash damage for Tank HE shells (and tiny spark splash for SPAA)
        AABB splashBox = new AABB(impactPos, impactPos).inflate(this.splashRadius);
        List<RcMilitaryEntity> nearby = sl.getEntitiesOfClass(RcMilitaryEntity.class, splashBox,
                v -> !v.isRemoved() && !v.isKnockedOut()
                        && v != directTarget
                        && !v.getUUID().equals(this.shooterVehicleUuid));
        for (RcMilitaryEntity victim : nearby) {
            if (victim.position().distanceTo(impactPos) <= this.splashRadius) {
                victim.applyShellHit(this.shooterVehicleUuid, this.damagePips);
            }
        }

        if (spaa) {
            sl.sendParticles(ParticleTypes.CRIT, impactPos.x, impactPos.y, impactPos.z, 8, 0.18, 0.18, 0.18, 0.12);
            sl.sendParticles(ParticleTypes.FLAME, impactPos.x, impactPos.y, impactPos.z, 4, 0.1, 0.1, 0.1, 0.05);
            sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.NEUTRAL, 0.55F, 1.75F);
        } else {
            sl.sendParticles(ParticleTypes.EXPLOSION, impactPos.x, impactPos.y, impactPos.z, 2, 0.25, 0.2, 0.25, 0.0);
            sl.sendParticles(ParticleTypes.FLAME, impactPos.x, impactPos.y, impactPos.z, 12, 0.35, 0.25, 0.35, 0.08);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, impactPos.x, impactPos.y + 0.2, impactPos.z, 6, 0.3, 0.2, 0.3, 0.04);
            sl.playSound(null, impactPos.x, impactPos.y, impactPos.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.NEUTRAL, 0.75F, 1.35F);
        }

        this.discard();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_IS_SPAA, tag.getBoolean("IsSpaa"));
        this.damagePips = Math.max(1, tag.getInt("DamagePips"));
        this.splashRadius = tag.contains("Splash") ? tag.getFloat("Splash") : 1.35F;
        if (tag.hasUUID("ShooterUuid")) {
            this.shooterVehicleUuid = tag.getUUID("ShooterUuid");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("IsSpaa", isSpaaRound());
        tag.putInt("DamagePips", this.damagePips);
        tag.putFloat("Splash", this.splashRadius);
        if (this.shooterVehicleUuid != null) {
            tag.putUUID("ShooterUuid", this.shooterVehicleUuid);
        }
    }
}
