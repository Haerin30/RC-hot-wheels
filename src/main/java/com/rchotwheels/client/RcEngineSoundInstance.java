package com.rchotwheels.client;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Continuous 3D positional RC Hot Wheels engine sound that smoothly modulates RPM pitch
 * across simulated 6-speed gear shifts, per-casting exhaust character, idle purr, and turbo redline!
 */
public class RcEngineSoundInstance extends AbstractTickableSoundInstance {
    private static final double MAX_AUDIBLE_DIST_SQR = 46.0 * 46.0;

    private final RcCarEntity car;
    private float smoothedPitch;
    private float smoothedVolume;
    private int lastGear = 1;
    private int shiftDipTicks = 0;
    private int idleStopTicks = 0;

    public RcEngineSoundInstance(RcCarEntity car) {
        super(ModSounds.RC_ENGINE_LOOP.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.car = car;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;
        this.x = car.getX();
        this.y = car.getY();
        this.z = car.getZ();
        this.smoothedPitch = 0.60F * getVariantPitchFactor(car.getVariant());
        this.smoothedVolume = 0.02F;
        this.pitch = this.smoothedPitch;
        this.volume = this.smoothedVolume;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public boolean canPlaySound() {
        return !this.car.isRemoved();
    }

    @Override
    public void tick() {
        if (this.car.isRemoved()) {
            this.stop();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        Entity listener = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
        if (listener == null || this.car.distanceToSqr(listener) > MAX_AUDIBLE_DIST_SQR) {
            this.stop();
            return;
        }

        this.x = this.car.getX();
        this.y = this.car.getY();
        this.z = this.car.getZ();

        boolean isActivePlayerCar = (this.car == RcClientController.getActiveCar());
        CarVariant variant = this.car.getVariant();
        float absSpeed = Math.abs(this.car.getSyncedSpeed());
        float normalMax = Math.max(0.25F, variant.getMaxNormalSpeed());
        float boostMax = Math.max(normalMax, variant.getMaxBoostSpeed());
        float speedNorm = Mth.clamp(absSpeed / boostMax, 0.0F, 1.0F);
        boolean boosting = this.car.isBoosting();

        // Simulate realistic 6-speed gear shifts so RPM sweeps up and dips slightly between gears!
        float gearFloat = Mth.clamp(speedNorm * 5.6F, 0.0F, 5.99F);
        int currentGear = absSpeed < 0.03F ? 0 : (1 + (int) gearFloat);
        if (currentGear > this.lastGear && currentGear >= 2) {
            this.shiftDipTicks = 3;
        }
        this.lastGear = currentGear;

        float gearRpm;
        if (currentGear == 0) {
            gearRpm = 0.0F;
        } else {
            float withinGear = gearFloat - (currentGear - 1);
            // Each higher gear starts slightly higher in the RPM band and climbs sharply
            gearRpm = Mth.clamp(0.22F + (currentGear - 1) * 0.10F + withinGear * 0.56F, 0.0F, 1.0F);
        }

        float basePitch;
        if (absSpeed < 0.025F) {
            // Soft realistic idle purr
            basePitch = 0.56F + 0.02F * Mth.sin(this.car.tickCount * 0.35F);
        } else if (boosting) {
            // High-RPM redline scream under turbo boost!
            basePitch = 1.38F + speedNorm * 0.44F;
        } else {
            basePitch = 0.66F + gearRpm * 0.78F;
            if (this.shiftDipTicks > 0) {
                basePitch -= 0.13F;
                this.shiftDipTicks--;
            }
        }

        float targetPitch = Mth.clamp(basePitch * getVariantPitchFactor(variant), 0.50F, 2.0F);

        float targetVolume;
        if (absSpeed < 0.025F) {
            if (isActivePlayerCar) {
                targetVolume = 0.10F;
                this.idleStopTicks = 0;
            } else {
                targetVolume = 0.0F;
                this.idleStopTicks++;
                if (this.idleStopTicks > 18 && this.smoothedVolume < 0.015F) {
                    this.stop();
                    return;
                }
            }
        } else {
            this.idleStopTicks = 0;
            float baseVol = isActivePlayerCar ? 0.34F : 0.22F;
            targetVolume = baseVol * (0.45F + 0.55F * speedNorm) + (boosting ? 0.08F : 0.0F);
        }

        this.smoothedPitch = Mth.lerp(0.28F, this.smoothedPitch, targetPitch);
        this.smoothedVolume = Mth.lerp(0.22F, this.smoothedVolume, targetVolume);
        this.pitch = this.smoothedPitch;
        this.volume = Math.max(0.001F, this.smoothedVolume);
    }

    private static float getVariantPitchFactor(CarVariant variant) {
        return switch (variant) {
            case FLAME_RUNNER -> 0.88F; // Deeper V8 muscle growl
            case BUGATTI -> 0.96F;      // Smooth twin-turbo W16 roar
            case MCLAREN -> 1.02F;      // Crisp V8 hypercar howl
            case PORSCHE_GT -> 1.06F;   // High-revving flat-6 zing
            case LAMBORGHINI -> 1.10F;  // Sharp V10 exotic shriek
            case F1_RACER -> 1.24F;     // Iconic high-RPM Formula 1 scream
        };
    }
}
