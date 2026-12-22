package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.item.RcCarItem;
import com.rchotwheels.item.RcControllerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RcHotWheelsMod.MODID);

    public static final DeferredItem<RcCarItem> RC_HOTWHEELS_CAR =
            ITEMS.register("rc_hotwheels_car", () -> new RcCarItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<RcControllerItem> RC_CONTROLLER =
            ITEMS.register("rc_controller", () -> new RcControllerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<BlockItem> RC_STALL =
            ITEMS.registerSimpleBlockItem("rc_stall", ModBlocks.RC_STALL);

    private ModItems() {}
}
