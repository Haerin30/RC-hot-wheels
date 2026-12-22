package com.rchotwheels.registry;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.block.ArenaSiteBlockEntity;
import com.rchotwheels.block.BattlePodiumBlockEntity;
import com.rchotwheels.block.RacePodiumBlockEntity;
import com.rchotwheels.block.RcGlassCaseBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RcHotWheelsMod.MODID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RcGlassCaseBlockEntity>> RC_GLASS_CASE =
            BLOCK_ENTITY_TYPES.register("rc_glass_case", () ->
                    BlockEntityType.Builder.of(RcGlassCaseBlockEntity::new, ModBlocks.RC_GLASS_CASE.get()).build(null)
            );

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ArenaSiteBlockEntity>> ARENA_SITE =
            BLOCK_ENTITY_TYPES.register("arena_site", () ->
                    BlockEntityType.Builder.of(ArenaSiteBlockEntity::new, ModBlocks.ARENA_SITE.get()).build(null)
            );

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RacePodiumBlockEntity>> RACE_PODIUM =
            BLOCK_ENTITY_TYPES.register("race_podium", () ->
                    BlockEntityType.Builder.of(RacePodiumBlockEntity::new, ModBlocks.RACE_PODIUM.get()).build(null)
            );

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BattlePodiumBlockEntity>> BATTLE_PODIUM =
            BLOCK_ENTITY_TYPES.register("battle_podium", () ->
                    BlockEntityType.Builder.of(BattlePodiumBlockEntity::new, ModBlocks.BATTLE_PODIUM.get()).build(null)
            );

    private ModBlockEntities() {}
}
