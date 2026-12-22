package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, RcHotWheelsMod.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> LINKED_CAR_UUID =
            DATA_COMPONENTS.registerComponentType(
                    "linked_car_uuid",
                    builder -> builder.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC)
            );

    private ModDataComponents() {}
}
