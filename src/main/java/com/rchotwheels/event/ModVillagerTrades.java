package com.rchotwheels.event;

import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.registry.ModItems;
import com.rchotwheels.registry.ModVillagers;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

import java.util.List;

/**
 * Registers RC Hot Wheels Dealer & Race Organizer trades and immediately unlocks ALL trades
 * at Master Level 5 so players never have to grind villager levels or miss randomized offers!
 */
public final class ModVillagerTrades {
    private static final String MASTER_UNLOCK_TAG = "rchotwheels_master_trades_v3";
    private static final int MASTER_LEVEL = 5;
    private static final int MASTER_XP = 250;

    private ModVillagerTrades() {}

    /**
     * Immediately upgrades an RC Dealer or RC Race Organizer villager to Master Level 5
     * and unlocks their complete curated trade catalog (including the Mystery RC Card Pack!).
     */
    public static void ensureAllTradesUnlocked(Villager villager) {
        VillagerData data = villager.getVillagerData();
        VillagerProfession prof = data.getProfession();
        boolean isDealer = prof == ModVillagers.RC_DEALER.get();
        boolean isOrganizer = prof == ModVillagers.RACE_ORGANIZER.get();
        boolean isMilitaryDealer = prof == ModVillagers.MILITARY_DEALER.get();
        boolean isBattleOrganizer = prof == ModVillagers.BATTLE_ORGANIZER.get();
        if (!isDealer && !isOrganizer && !isMilitaryDealer && !isBattleOrganizer) {
            return;
        }

        if (villager.getPersistentData().getBoolean(MASTER_UNLOCK_TAG)
                && data.getLevel() >= MASTER_LEVEL
                && !villager.getOffers().isEmpty()) {
            return;
        }

        villager.setVillagerData(data.setLevel(MASTER_LEVEL));
        if (villager.getVillagerXp() < MASTER_XP) {
            villager.setVillagerXp(MASTER_XP);
        }

        MerchantOffers offers = villager.getOffers();
        offers.clear();
        if (isDealer) {
            addAllDealerOffers(offers);
        } else if (isOrganizer) {
            addAllOrganizerOffers(offers);
        } else if (isMilitaryDealer) {
            addAllMilitaryDealerOffers(offers);
        } else {
            addAllBattleOrganizerOffers(offers);
        }

        villager.getPersistentData().putBoolean(MASTER_UNLOCK_TAG, true);
    }

    private static void addAllMilitaryDealerOffers(MerchantOffers offers) {
        // RC Remote Controller
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 5),
                new ItemStack(ModItems.RC_CONTROLLER.get(), 1),
                6, 5, 0.05F
        ));
        // All 4 RC Tanks & SPAAs!
        for (MilitaryVariant v : MilitaryVariant.values()) {
            offers.add(new MerchantOffer(
                    new ItemCost(Items.EMERALD, v.getTradeEmeraldCost()),
                    new ItemStack(ModItems.getMilitaryItem(v), 1),
                    4, 20, 0.05F
            ));
        }
        // Military Battle Arena Blueprint (57x57)
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 16),
                new ItemStack(ModItems.BATTLE_ARENA_BLUEPRINT.get(), 1),
                4, 20, 0.05F
        ));
        // Military Camp & Cover Blocks
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.MILITARY_STALL.get(), 1),
                6, 15, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.BATTLE_PODIUM.get(), 1),
                6, 15, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.SANDSTONE_WALL, 16),
                12, 8, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.DEEPSLATE_BRICKS, 16),
                12, 8, 0.05F
        ));
        // Emerald Buybacks
        offers.add(new MerchantOffer(
                new ItemCost(Items.IRON_INGOT, 4),
                new ItemStack(Items.EMERALD, 1),
                12, 8, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.GUNPOWDER, 6),
                new ItemStack(Items.EMERALD, 1),
                12, 10, 0.05F
        ));
    }

    private static void addAllBattleOrganizerOffers(MerchantOffers offers) {
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 16),
                new ItemStack(ModItems.BATTLE_ARENA_BLUEPRINT.get(), 1),
                4, 20, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.FIREWORK_ROCKET, 8),
                12, 5, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 18),
                new ItemStack(ModItems.getMilitaryItem(MilitaryVariant.ABRAMS_TANK), 1),
                4, 20, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 20),
                new ItemStack(ModItems.getMilitaryItem(MilitaryVariant.GEPARD_SPAA), 1),
                4, 20, 0.05F
        ));
    }

    private static void addAllDealerOffers(MerchantOffers offers) {
        // Featured Mystery RC Card Pack (better cars are rarer!)
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 10),
                new ItemStack(ModItems.MYSTERY_CARD_PACK.get(), 1),
                8, 10, 0.05F
        ));
        // RC Remote Controller
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 5),
                new ItemStack(ModItems.RC_CONTROLLER.get(), 1),
                6, 5, 0.05F
        ));
        // All 22 Mint-in-Box Carded RC Castings (Common -> Rare -> Epic -> Legendary)
        for (CarVariant variant : CarVariant.values()) {
            int maxUses = variant.isLegendary() ? 3 : (variant.isEpicOrBetter() ? 4 : 6);
            int xp = variant.isLegendary() ? 30 : (variant.isEpicOrBetter() ? 18 : 10);
            offers.add(new MerchantOffer(
                    new ItemCost(Items.EMERALD, variant.getTradeEmeraldCost()),
                    new ItemStack(ModItems.getCardedItem(variant), 1),
                    maxUses, xp, 0.05F
            ));
        }
        // Arena Blueprints
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 14),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                4, 15, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                3, 25, 0.05F
        ));
        // Showroom & Track Building Supplies
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.RC_GLASS_CASE.get(), 2),
                12, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.HOTWHEELS_TRACK.get(), 16),
                12, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.ASPHALT_ROAD.get(), 16),
                12, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_BOOST_PAD.get(), 2),
                10, 15, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_RAMP.get(), 2),
                10, 15, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.PACKED_ICE, 8),
                12, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.RC_STALL.get(), 1),
                6, 20, 0.05F
        ));
        // Emerald Buybacks
        offers.add(new MerchantOffer(
                new ItemCost(Items.IRON_INGOT, 4),
                new ItemStack(Items.EMERALD, 1),
                12, 8, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.REDSTONE, 12),
                new ItemStack(Items.EMERALD, 1),
                14, 10, 0.05F
        ));
    }

    private static void addAllOrganizerOffers(MerchantOffers offers) {
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 10),
                new ItemStack(ModItems.MYSTERY_CARD_PACK.get(), 1),
                6, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.FIREWORK_ROCKET, 8),
                12, 5, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 3),
                new ItemStack(ModItems.HOTWHEELS_TRACK.get(), 16),
                12, 5, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_BOOST_PAD.get(), 2),
                10, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_RAMP.get(), 2),
                10, 10, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 14),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                4, 15, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                3, 25, 0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemCost(Items.EMERALD, 20),
                new ItemStack(ModItems.getCardedItem(CarVariant.F1_RACER), 1),
                4, 30, 0.05F
        ));
    }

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

        // Keep standard VillagerTradesEvent entries populated for JEI/mod compatibility
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 10),
                new ItemStack(ModItems.MYSTERY_CARD_PACK.get(), 1),
                8, 10, 0.05F
        ));
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 8),
                new ItemStack(ModItems.getCardedItem(CarVariant.FLAME_RUNNER), 1),
                6, 5, 0.05F
        ));
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 5),
                new ItemStack(ModItems.RC_CONTROLLER.get(), 1),
                6, 5, 0.05F
        ));

        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 12),
                new ItemStack(ModItems.getCardedItem(CarVariant.MCLAREN), 1),
                5, 10, 0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 12),
                new ItemStack(ModItems.getCardedItem(CarVariant.PORSCHE_GT), 1),
                5, 10, 0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 14),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                4, 15, 0.05F
        ));

        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 16),
                new ItemStack(ModItems.getCardedItem(CarVariant.LAMBORGHINI), 1),
                4, 15, 0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.RC_GLASS_CASE.get(), 2),
                12, 10, 0.05F
        ));

        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 18),
                new ItemStack(ModItems.getCardedItem(CarVariant.F1_RACER), 1),
                4, 20, 0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                3, 25, 0.05F
        ));

        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.getCardedItem(CarVariant.BUGATTI), 1),
                3, 30, 0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 6),
                new ItemStack(ModItems.RC_STALL.get(), 1),
                6, 20, 0.05F
        ));
    }

    private static void addOrganizerTrades(Int2ObjectMap<List<VillagerTrades.ItemListing>> trades) {
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 10),
                new ItemStack(ModItems.MYSTERY_CARD_PACK.get(), 1),
                6, 10, 0.05F
        ));
        trades.get(1).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 2),
                new ItemStack(Items.FIREWORK_ROCKET, 8),
                12, 5, 0.05F
        ));
        trades.get(2).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 4),
                new ItemStack(ModItems.TRACK_BOOST_PAD.get(), 2),
                10, 10, 0.05F
        ));
        trades.get(3).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 14),
                new ItemStack(ModItems.ARENA_BLUEPRINT.get(), 1),
                4, 15, 0.05F
        ));
        trades.get(4).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 24),
                new ItemStack(ModItems.MEGA_ARENA_BLUEPRINT.get(), 1),
                3, 25, 0.05F
        ));
        trades.get(5).add((trader, rand) -> new MerchantOffer(
                new ItemCost(Items.EMERALD, 20),
                new ItemStack(ModItems.getCardedItem(CarVariant.F1_RACER), 1),
                4, 30, 0.05F
        ));
    }
}
