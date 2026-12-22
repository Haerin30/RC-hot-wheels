package com.rchotwheels.client;

import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Continuous 3D Nitro / Turbo jet spool & supercharger whine loop while an RC car is boosting!
 */
public class RcBoostSoundInstance extends AbstractTickableSoundInstance {
    private static final double MAX_AUDIBLE_DIST_SQR = 46.0 * 46.0;

    private final RcCarEntity car;
    private float smoothedVolume = 0.01F;
    private float smoothedPitch = 0.96F;

    public RcBoostSoundInstance(RcCarEntity car) {
        super(ModSounds.RC_BOOST_LOOP.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.car = car;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;
        this.x = car.getX();
        this.y = car.getY();
        this.z = car.getZ();
        this.volume = 0.01F;
        this.pitch = 0.96F;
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

        boolean boosting = this.car.isBoosting();
        boolean isActive = (this.car == RcClientController.getActiveCar());

        if (boosting) {
            float speedNorm = Mth.clamp(Math.abs(this.car.getSyncedSpeed()) / Math.max(0.4F, this.car.getVariant().getMaxBoostSpeed()), 0.0F, 1.0F);
            float targetVol = isActive ? 0.36F : 0.20F;
            float targetPitch = 0.95F + speedNorm * 0.35F;
            this.smoothedVolume = Mth.lerp(0.32F, this.smoothedVolume, targetVol);
            this.smoothedPitch = Mth.lerp(0.22F, this.smoothedPitch, targetPitch);
        } else {
            this.smoothedVolume = Mth.lerp(0.35F, this.smoothedVolume, 0.0F);
            if (this.smoothedVolume < 0.015F) {
                this.stop();
                return;
            }
        }

        this.volume = Math.max(0.001F, this.smoothedVolume);
        this.pitch = Mth.clamp(this.smoothedPitch, 0.80F, 1.50F);
    }
}
