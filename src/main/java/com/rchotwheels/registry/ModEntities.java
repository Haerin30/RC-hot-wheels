package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.CardedDisplayEntity;
import com.rchotwheels.entity.RcCarEntity;
import com.rchotwheels.entity.RcMilitaryEntity;
import com.rchotwheels.entity.RcShellEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, RcHotWheelsMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<RcCarEntity>> RC_CAR =
            ENTITY_TYPES.register("rc_car", () ->
                    EntityType.Builder.<RcCarEntity>of(RcCarEntity::new, MobCategory.MISC)
                            .sized(0.75F, 0.42F)
                            .eyeHeight(0.32F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(RcHotWheelsMod.id("rc_car").toString())
            );

    public static final DeferredHolder<EntityType<?>, EntityType<CardedDisplayEntity>> CARDED_DISPLAY =
            ENTITY_TYPES.register("carded_display", () ->
                    EntityType.Builder.<CardedDisplayEntity>of(CardedDisplayEntity::new, MobCategory.MISC)
                            .sized(0.54F, 0.72F)
                            .clientTrackingRange(8)
                            .updateInterval(20)
                            .build(RcHotWheelsMod.id("carded_display").toString())
            );

    public static final DeferredHolder<EntityType<?>, EntityType<RcMilitaryEntity>> RC_MILITARY =
            ENTITY_TYPES.register("rc_military", () ->
                    EntityType.Builder.<RcMilitaryEntity>of(RcMilitaryEntity::new, MobCategory.MISC)
                            .sized(0.88F, 0.56F)
                            .eyeHeight(1.02F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(RcHotWheelsMod.id("rc_military").toString())
            );

    public static final DeferredHolder<EntityType<?>, EntityType<RcShellEntity>> RC_SHELL =
            ENTITY_TYPES.register("rc_shell", () ->
                    EntityType.Builder.<RcShellEntity>of(RcShellEntity::new, MobCategory.MISC)
                            .sized(0.24F, 0.24F)
                            .clientTrackingRange(48)
                            .updateInterval(1)
                            .build(RcHotWheelsMod.id("rc_shell").toString())
            );

    private ModEntities() {}
}
