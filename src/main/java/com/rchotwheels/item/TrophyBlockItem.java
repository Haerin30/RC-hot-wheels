package com.rchotwheels.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class TrophyBlockItem extends BlockItem {
    private final String tierKey;
    private final ChatFormatting color;
    private final boolean foil;

    public TrophyBlockItem(Block block, Properties properties, String tierKey, ChatFormatting color, boolean foil) {
        super(block, properties);
        this.tierKey = tierKey;
        this.color = color;
        this.foil = foil;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.foil;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.trophy." + this.tierKey)
                .withStyle(this.color, ChatFormatting.BOLD));
        tooltipComponents.add(Component.translatable("tooltip.rchotwheels.trophy.place")
                .withStyle(ChatFormatting.GRAY));
    }
}
