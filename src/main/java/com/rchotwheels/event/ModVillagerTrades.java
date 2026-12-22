package com.rchotwheels.event;

import com.rchotwheels.entity.CarVariant;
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
        if (event.getType() == ModVillagers.RACE_ORGANIZER.get()) {
            addOrganizerTrades(event.getTrades());
            return;
        }
        if (event.getType() != ModVillagers.RC_DEALER.get()) {
            return;
        }

        Int2ObjectMap<List<VillagerTrades.ItemListing>> trades = event.getTrades();

        // Level 1 (Novice): Guaranteed Carded Flame Runner + Remote Controller!
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 8),
                new ItemStack(ModItems.getCardedItem(CarVariant.FLAME_RUNNER), 1),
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

        // Level 2 (Apprentice): Carded McLaren P1 & Porsche 911 GT3 + part buyback
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 12),
                new ItemStack(ModItems.getCardedItem(CarVariant.MCLAREN), 1),
                5,
                10,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 12),
                new ItemStack(ModItems.getCardedItem(CarVariant.PORSCHE_GT), 1),
                5,
                10,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 16),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                3,
                15,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.IRON_INGOT, 4),
                new ItemStack(Items.EMERALD, 1),
                12,
                8,
                0.05F
        ));

        // Level 3 (Journeyman): Carded Lamborghini Aventador + Hot Wheels orange track blocks + redstone buyback
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 16),
                new ItemStack(ModItems.getCardedItem(CarVariant.LAMBORGHINI), 1),
                4,
                15,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.HOTWHEELS_TRACK.get(), 16),
                12,
                10,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.RC_GLASS_CASE.get(), 2),
                12,
                10,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.ASPHALT_ROAD.get(), 16),
                12,
                10,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.REDSTONE, 12),
                new ItemStack(Items.EMERALD, 1),
                14,
                10,
                0.05F
        ));

        // Level 4 (Expert): Guaranteed Carded Formula 1 RC + Packed Ice drift arena tiles!
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 18),
                new ItemStack(ModItems.getCardedItem(CarVariant.F1_RACER), 1),
                4,
                20,
                0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 28),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                2,
                25,
                0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_BOOST_PAD.get(), 2),
                10,
                15,
                0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_RAMP.get(), 2),
                10,
                15,
                0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.PACKED_ICE, 8),
                12,
                15,
                0.05F
        ));

        // Level 5 (Master): Guaranteed Legendary Carded Bugatti Chiron RC + RC Stall!
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.getCardedItem(CarVariant.BUGATTI), 1),
                3,
                30,
                0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 22),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                3,
                30,
                0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 12),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                4,
                30,
                0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.RC_STALL.get(), 1),
                6,
                25,
                0.05F
        ));
    }

    private static void addOrganizerTrades(Int2ObjectMap<List<VillagerTrades.ItemListing>> trades) {
        // Race Organizer trades (accessible via Sneak + Right-Click when no race is running!)
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.FIREWORK_ROCKET, 8),
                12,
                5,
                0.05F
        ));
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.HOTWHEELS_TRACK.get(), 16),
                12,
                5,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_BOOST_PAD.get(), 2),
                10,
                10,
                0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_RAMP.get(), 2),
                10,
                10,
                0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 14),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                4,
                15,
                0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                3,
                25,
                0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 20),
                new ItemStack(ModItems.getCardedItem(CarVariant.F1_RACER), 1),
                4,
                30,
                0.05F
        ));
    }
}
