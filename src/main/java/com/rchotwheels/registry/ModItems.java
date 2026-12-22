package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.entity.CarVariant;
import com.rchotwheels.entity.MilitaryVariant;
import com.rchotwheels.item.ArenaBlueprintItem;
import com.rchotwheels.item.CardedCarItem;
import com.rchotwheels.item.MysteryCardItem;
import com.rchotwheels.item.RcCarItem;
import com.rchotwheels.item.RcControllerItem;
import com.rchotwheels.item.RcMilitaryItem;
import com.rchotwheels.item.TrophyBlockItem;
import com.rchotwheels.world.ArenaType;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RcHotWheelsMod.MODID);

    public static final Map<CarVariant, DeferredItem<RcCarItem>> CAR_ITEMS = new EnumMap<>(CarVariant.class);
    public static final Map<CarVariant, DeferredItem<CardedCarItem>> CARDED_ITEMS = new EnumMap<>(CarVariant.class);
    public static final Map<MilitaryVariant, DeferredItem<RcMilitaryItem>> MILITARY_ITEMS = new EnumMap<>(MilitaryVariant.class);

    static {
        for (CarVariant variant : CarVariant.values()) {
            CAR_ITEMS.put(variant, ITEMS.register(
                    variant.getCarItemId(),
                    () -> new RcCarItem(variant, new Item.Properties().stacksTo(1))
            ));
            CARDED_ITEMS.put(variant, ITEMS.register(
                    variant.getCardedItemId(),
                    () -> new CardedCarItem(variant, new Item.Properties().stacksTo(16))
            ));
        }
        for (MilitaryVariant variant : MilitaryVariant.values()) {
            MILITARY_ITEMS.put(variant, ITEMS.register(
                    variant.getItemId(),
                    () -> new RcMilitaryItem(variant, new Item.Properties().stacksTo(1))
            ));
        }
    }

    public static final DeferredItem<RcCarItem> RC_HOTWHEELS_CAR = CAR_ITEMS.get(CarVariant.FLAME_RUNNER);

    public static final DeferredItem<RcControllerItem> RC_CONTROLLER =
            ITEMS.register("rc_controller", () -> new RcControllerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<MysteryCardItem> MYSTERY_CARD_PACK =
            ITEMS.register("mystery_card_pack", () -> new MysteryCardItem(new Item.Properties().stacksTo(16)));

    public static final DeferredItem<BlockItem> RC_STALL =
            ITEMS.registerSimpleBlockItem("rc_stall", ModBlocks.RC_STALL);

    public static final DeferredItem<BlockItem> RACE_PODIUM =
            ITEMS.registerSimpleBlockItem("race_podium", ModBlocks.RACE_PODIUM);

    public static final DeferredItem<BlockItem> MILITARY_STALL =
            ITEMS.registerSimpleBlockItem("military_stall", ModBlocks.MILITARY_STALL);

    public static final DeferredItem<BlockItem> BATTLE_PODIUM =
            ITEMS.registerSimpleBlockItem("battle_podium", ModBlocks.BATTLE_PODIUM);

    public static final DeferredItem<BlockItem> RC_GLASS_CASE =
            ITEMS.registerSimpleBlockItem("rc_glass_case", ModBlocks.RC_GLASS_CASE);

    public static final DeferredItem<BlockItem> HOTWHEELS_TRACK =
            ITEMS.registerSimpleBlockItem("hotwheels_track", ModBlocks.HOTWHEELS_TRACK);

    public static final DeferredItem<BlockItem> TRACK_BOOST_PAD =
            ITEMS.registerSimpleBlockItem("track_boost_pad", ModBlocks.TRACK_BOOST_PAD);

    public static final DeferredItem<BlockItem> TRACK_RAMP =
            ITEMS.registerSimpleBlockItem("track_ramp", ModBlocks.TRACK_RAMP);

    public static final DeferredItem<BlockItem> ASPHALT_ROAD =
            ITEMS.registerSimpleBlockItem("asphalt_road", ModBlocks.ASPHALT_ROAD);

    public static final DeferredItem<ArenaBlueprintItem> ARENA_BLUEPRINT =
            ITEMS.register("arena_blueprint", () -> new ArenaBlueprintItem(ArenaType.GRAND_PRIX, new Item.Properties().stacksTo(4)));

    public static final DeferredItem<ArenaBlueprintItem> MEGA_ARENA_BLUEPRINT =
            ITEMS.register("mega_arena_blueprint", () -> new ArenaBlueprintItem(ArenaType.MEGA_CIRCUIT, new Item.Properties().stacksTo(4)));

    public static final DeferredItem<ArenaBlueprintItem> BATTLE_ARENA_BLUEPRINT =
            ITEMS.register("battle_arena_blueprint", () -> new ArenaBlueprintItem(ArenaType.BATTLE_ARENA, new Item.Properties().stacksTo(4)));

    public static final DeferredItem<TrophyBlockItem> BRONZE_TROPHY =
            ITEMS.register("bronze_trophy", () -> new TrophyBlockItem(
                    ModBlocks.BRONZE_TROPHY.get(), new Item.Properties().stacksTo(16), "bronze", ChatFormatting.GOLD, false));

    public static final DeferredItem<TrophyBlockItem> GOLD_TROPHY =
            ITEMS.register("gold_trophy", () -> new TrophyBlockItem(
                    ModBlocks.GOLD_TROPHY.get(), new Item.Properties().stacksTo(16), "gold", ChatFormatting.YELLOW, false));

    public static final DeferredItem<TrophyBlockItem> DIAMOND_TROPHY =
            ITEMS.register("diamond_trophy", () -> new TrophyBlockItem(
                    ModBlocks.DIAMOND_TROPHY.get(), new Item.Properties().stacksTo(16), "diamond", ChatFormatting.AQUA, true));

    public static RcCarItem getCarItem(CarVariant variant) {
        return CAR_ITEMS.get(variant).get();
    }

    public static CardedCarItem getCardedItem(CarVariant variant) {
        return CARDED_ITEMS.get(variant).get();
    }

    public static RcMilitaryItem getMilitaryItem(MilitaryVariant variant) {
        return MILITARY_ITEMS.get(variant).get();
    }

    private ModItems() {}
}
