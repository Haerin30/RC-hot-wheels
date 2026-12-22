package com.rchotwheels;

import com.mojang.logging.LogUtils;
import com.rchotwheels.event.ModVillagerTrades;
import com.rchotwheels.network.ModNetwork;
import com.rchotwheels.registry.ModBlocks;
import com.rchotwheels.registry.ModCreativeTabs;
import com.rchotwheels.registry.ModDataComponents;
import com.rchotwheels.registry.ModEntities;
import com.rchotwheels.registry.ModItems;
import com.rchotwheels.registry.ModVillagers;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(RcHotWheelsMod.MODID)
public class RcHotWheelsMod {
    public static final String MODID = "rchotwheels";
    public static final Logger LOGGER = LogUtils.getLogger();

    public RcHotWheelsMod(IEventBus modEventBus, ModContainer modContainer) {
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModVillagers.POI_TYPES.register(modEventBus);
        ModVillagers.VILLAGER_PROFESSIONS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(ModNetwork::registerPayloads);
        NeoForge.EVENT_BUS.register(ModVillagerTrades.class);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
