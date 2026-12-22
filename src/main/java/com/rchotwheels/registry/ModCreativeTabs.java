package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.MilitaryVariant;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RcHotWheelsMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> RC_HOTWHEELS_TAB =
            CREATIVE_MODE_TABS.register("rc_hotwheels", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.rchotwheels"))
                    .icon(() -> ModItems.RC_HOTWHEELS_CAR.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.RC_CONTROLLER.get());
                        output.accept(ModItems.RC_STALL.get());
                        output.accept(ModItems.RACE_PODIUM.get());
                        output.accept(ModItems.MILITARY_STALL.get());
                        output.accept(ModItems.BATTLE_PODIUM.get());
                        output.accept(ModItems.RC_GLASS_CASE.get());
                        output.accept(ModItems.HOTWHEELS_TRACK.get());
                        output.accept(ModItems.TRACK_BOOST_PAD.get());
                        output.accept(ModItems.TRACK_RAMP.get());
                        output.accept(ModItems.ASPHALT_ROAD.get());
                        output.accept(ModItems.ARENA_BLUEPRINT.get());
                        output.accept(ModItems.MEGA_ARENA_BLUEPRINT.get());
                        output.accept(ModItems.BATTLE_ARENA_BLUEPRINT.get());
                        output.accept(ModItems.BRONZE_TROPHY.get());
                        output.accept(ModItems.GOLD_TROPHY.get());
                        output.accept(ModItems.DIAMOND_TROPHY.get());
                        output.accept(ModItems.MYSTERY_CARD_PACK.get());
                        for (MilitaryVariant variant : MilitaryVariant.values()) {
                            output.accept(ModItems.getMilitaryItem(variant));
                        }
                        for (CarVariant variant : CarVariant.values()) {
                            output.accept(ModItems.getCardedItem(variant));
                        }
                        for (CarVariant variant : CarVariant.values()) {
                            output.accept(ModItems.getCarItem(variant));
                        }
                    })
                    .build()
            );

    private ModCreativeTabs() {}
}
