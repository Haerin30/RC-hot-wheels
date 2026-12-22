package com.rchotwheels.registry;

import com.google.common.collect.ImmutableSet;
import com.rchotwheels.RcHotWheelsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModVillagers {
    public static final DeferredRegister<PoiType> POI_TYPES =
            DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, RcHotWheelsMod.MODID);

    public static final DeferredRegister<VillagerProfession> VILLAGER_PROFESSIONS =
            DeferredRegister.create(Registries.VILLAGER_PROFESSION, RcHotWheelsMod.MODID);

    public static final DeferredHolder<PoiType, PoiType> RC_STALL_POI = POI_TYPES.register(
            "rc_stall_poi",
            () -> new PoiType(
                    ImmutableSet.copyOf(ModBlocks.RC_STALL.get().getStateDefinition().getPossibleStates()),
                    1,
                    1
            )
    );

    public static final DeferredHolder<PoiType, PoiType> RACE_PODIUM_POI = POI_TYPES.register(
            "race_podium_poi",
            () -> new PoiType(
                    ImmutableSet.copyOf(ModBlocks.RACE_PODIUM.get().getStateDefinition().getPossibleStates()),
                    1,
                    1
            )
    );

    public static final DeferredHolder<VillagerProfession, VillagerProfession> RC_DEALER = VILLAGER_PROFESSIONS.register(
            "rc_dealer",
            () -> new VillagerProfession(
                    "rc_dealer",
                    holder -> holder.value() == RC_STALL_POI.get(),
                    holder -> holder.value() == RC_STALL_POI.get(),
                    ImmutableSet.of(),
                    ImmutableSet.of(),
                    SoundEvents.VILLAGER_WORK_TOOLSMITH
            )
    );

    public static final DeferredHolder<VillagerProfession, VillagerProfession> RACE_ORGANIZER = VILLAGER_PROFESSIONS.register(
            "race_organizer",
            () -> new VillagerProfession(
                    "race_organizer",
                    holder -> holder.value() == RACE_PODIUM_POI.get(),
                    holder -> holder.value() == RACE_PODIUM_POI.get(),
                    ImmutableSet.of(),
                    ImmutableSet.of(),
                    SoundEvents.VILLAGER_WORK_CARTOGRAPHER
            )
    );

    private ModVillagers() {}
}
