package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, RcHotWheelsMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> RC_ENGINE_LOOP =
            register("rc_engine_loop");

    public static final DeferredHolder<SoundEvent, SoundEvent> RC_DRIFT_LOOP =
            register("rc_drift_loop");

    public static final DeferredHolder<SoundEvent, SoundEvent> RC_BOOST_LOOP =
            register("rc_boost_loop");

    public static final DeferredHolder<SoundEvent, SoundEvent> RC_TURBO_POP =
            register("rc_turbo_pop");

    private ModSounds() {}

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(RcHotWheelsMod.id(name)));
    }
}
