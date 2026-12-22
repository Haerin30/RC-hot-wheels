package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.block.RcGlassCaseBlock;
import com.rchotwheels.block.RcStallBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RcHotWheelsMod.MODID);

    public static final DeferredBlock<RcStallBlock> RC_STALL = BLOCKS.register(
            "rc_stall",
            () -> new RcStallBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)
                    .noOcclusion())
    );

    public static final DeferredBlock<RcGlassCaseBlock> RC_GLASS_CASE = BLOCKS.register(
            "rc_glass_case",
            () -> new RcGlassCaseBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F)
                    .sound(SoundType.GLASS)
                    .lightLevel(state -> 5)
                    .noOcclusion())
    );

    private ModBlocks() {}
}
