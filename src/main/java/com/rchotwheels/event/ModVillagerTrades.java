package com.rchotwheels.event;

import com.rchotwheels.registry.ModItems;
import com.rchotwheels.registry.ModVillagers;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

import java.util.List;

public final class ModVillagerTrades {
    private ModVillagerTrades() {}

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != ModVillagers.RC_DEALER.get()) {
            return;
        }

        Int2ObjectMap<List<VillagerTrades.ItemListing>> trades = event.getTrades();

        // Level 1 (Novice): Buy your first RC Hot Wheels car & controller with emeralds, or sell redstone
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 8),
                new ItemStack(ModItems.RC_HOTWHEELS_CAR.get(), 1),
                6,
                5,
                0.05F
        ));
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 5),
                new ItemStack(ModItems.RC_CONTROLLER.get(), 1),
                6,
                5,
                0.05F
        ));
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.REDSTONE, 12),
                new ItemStack(Items.EMERALD, 1),
                12,
                2,
                0.05F
        ));

        // Level 2 (Apprentice): Sell iron/copper parts for emeralds & grab stunt supplies
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.IRON_INGOT, 4),
                new ItemStack(Items.EMERALD, 1),
                12,
                10,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.COPPER_INGOT, 6),
                new ItemStack(Items.EMERALD, 1),
                12,
                10,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(Items.SLIME_BLOCK, 4),
                8,
                10,
                0.05F
        ));

        // Level 3 (Journeyman): Discounted controller & Hot Wheels orange track blocks
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.RC_CONTROLLER.get(), 1),
                8,
                15,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(Items.ORANGE_CONCRETE, 16),
                12,
                12,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.COAL, 12),
                new ItemStack(Items.EMERALD, 1),
                16,
                10,
                0.05F
        ));

        // Level 4 (Expert): Bulk RC cars & packed ice drift-arena blocks
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.RC_HOTWHEELS_CAR.get(), 1),
                10,
                20,
                0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.PACKED_ICE, 8),
                12,
                15,
                0.05F
        ));

        // Level 5 (Master): Best collector prices on cars, controllers, and extra RC stalls
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 5),
                new ItemStack(ModItems.RC_HOTWHEELS_CAR.get(), 1),
                16,
                30,
                0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.RC_CONTROLLER.get(), 1),
                16,
                30,
                0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.RC_STALL.get(), 1),
                6,
                30,
                0.05F
        ));
    }
}
