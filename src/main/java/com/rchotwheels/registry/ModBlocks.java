package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.block.ArenaSiteBlock;
import com.rchotwheels.block.AsphaltRoadBlock;
import com.rchotwheels.block.BattlePodiumBlock;
import com.rchotwheels.block.HotWheelsTrackBlock;
import com.rchotwheels.block.MilitaryStallBlock;
import com.rchotwheels.block.RacePodiumBlock;
import com.rchotwheels.block.RcGlassCaseBlock;
import com.rchotwheels.block.RcStallBlock;
import com.rchotwheels.block.TrackBoostPadBlock;
import com.rchotwheels.block.TrackRampBlock;
import com.rchotwheels.block.TrophyBlock;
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

    public static final DeferredBlock<HotWheelsTrackBlock> HOTWHEELS_TRACK = BLOCKS.register(
            "hotwheels_track",
            () -> new HotWheelsTrackBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.2F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<TrackBoostPadBlock> TRACK_BOOST_PAD = BLOCKS.register(
            "track_boost_pad",
            () -> new TrackBoostPadBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.5F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 8)
                    .noOcclusion())
    );

    public static final DeferredBlock<TrackRampBlock> TRACK_RAMP = BLOCKS.register(
            "track_ramp",
            () -> new TrackRampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.5F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<AsphaltRoadBlock> ASPHALT_ROAD = BLOCKS.register(
            "asphalt_road",
            () -> new AsphaltRoadBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(2.0F)
                    .sound(SoundType.STONE))
    );

    public static final DeferredBlock<ArenaSiteBlock> ARENA_SITE = BLOCKS.register(
            "arena_site",
            () -> new ArenaSiteBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0F)
                    .sound(SoundType.WOOD)
                    .lightLevel(state -> 10)
                    .noOcclusion())
    );

    public static final DeferredBlock<RacePodiumBlock> RACE_PODIUM = BLOCKS.register(
            "race_podium",
            () -> new RacePodiumBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)
                    .lightLevel(state -> 6)
                    .noOcclusion())
    );

    public static final DeferredBlock<MilitaryStallBlock> MILITARY_STALL = BLOCKS.register(
            "military_stall",
            () -> new MilitaryStallBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(2.5F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<BattlePodiumBlock> BATTLE_PODIUM = BLOCKS.register(
            "battle_podium",
            () -> new BattlePodiumBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(2.5F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 6)
                    .noOcclusion())
    );

    public static final DeferredBlock<TrophyBlock> BRONZE_TROPHY = BLOCKS.register(
            "bronze_trophy",
            () -> new TrophyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.5F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final DeferredBlock<TrophyBlock> GOLD_TROPHY = BLOCKS.register(
            "gold_trophy",
            () -> new TrophyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(1.5F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 5)
                    .noOcclusion())
    );

    public static final DeferredBlock<TrophyBlock> DIAMOND_TROPHY = BLOCKS.register(
            "diamond_trophy",
            () -> new TrophyBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DIAMOND)
                    .strength(1.8F)
                    .sound(SoundType.AMETHYST)
                    .lightLevel(state -> 8)
                    .noOcclusion())
    );

    private ModBlocks() {}
}
