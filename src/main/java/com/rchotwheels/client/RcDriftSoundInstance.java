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
 * Continuous 3D tire screech / rubber asphalt skid loop that smoothly fades in while an RC car drifts
 * and rises in pitch as Mini-Turbo drift charge builds!
 */
public class RcDriftSoundInstance extends AbstractTickableSoundInstance {
    private static final double MAX_AUDIBLE_DIST_SQR = 42.0 * 42.0;

    private final RcCarEntity car;
    private float smoothedVolume = 0.01F;
    private float smoothedPitch = 0.92F;

    public RcDriftSoundInstance(RcCarEntity car) {
        super(ModSounds.RC_DRIFT_LOOP.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.car = car;
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;
        this.x = car.getX();
        this.y = car.getY();
        this.z = car.getZ();
        this.volume = 0.01F;
        this.pitch = 0.92F;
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

        boolean drifting = this.car.isDrifting() && Math.abs(this.car.getSyncedSpeed()) > 0.14F;
        boolean isActive = (this.car == RcClientController.getActiveCar());

        if (drifting) {
            float charge = Mth.clamp(this.car.getDriftCharge(), 0.0F, 1.0F);
            float targetVol = (isActive ? 0.34F : 0.20F) + charge * 0.10F;
            float targetPitch = 0.88F + charge * 0.32F;
            this.smoothedVolume = Mth.lerp(0.30F, this.smoothedVolume, targetVol);
            this.smoothedPitch = Mth.lerp(0.25F, this.smoothedPitch, targetPitch);
        } else {
            this.smoothedVolume = Mth.lerp(0.35F, this.smoothedVolume, 0.0F);
            if (this.smoothedVolume < 0.015F) {
                this.stop();
                return;
            }
        }

        this.volume = Math.max(0.001F, this.smoothedVolume);
        this.pitch = Mth.clamp(this.smoothedPitch, 0.70F, 1.45F);
    }
}
