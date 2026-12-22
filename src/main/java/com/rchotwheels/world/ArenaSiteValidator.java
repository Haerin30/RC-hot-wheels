package com.rchotwheels.world;

import com.rchotwheels.RcHotWheelsMod;
import com.rchotwheels.block.ArenaSiteBlock;
import com.rchotwheels.block.AsphaltRoadBlock;
import com.rchotwheels.block.HotWheelsTrackBlock;
import com.rchotwheels.block.RacePodiumBlock;
import com.rchotwheels.block.TrophyBlock;
import com.rchotwheels.entity.CardedDisplayEntity;
import com.rchotwheels.entity.RcCarEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Scans the exact organic curved footprint of an Arena Blueprint before construction starts
 * so players receive a clear warning if their base, chests, beds, or another arena would be overwritten.
 */
public final class ArenaSiteValidator {
    public static final int SCAN_MIN_Y_OFFSET = -1;
    public static final int SCAN_MAX_Y_OFFSET = 7;

    public enum RiskLevel {
        SAFE,
        CAUTION,
        DANGER
    }

    public record ValidationReport(
            int structureBlocks,
            int containerBlocks,
            int entityCount,
            int unloadedChunks,
            boolean hasBeds,
            boolean hasExistingArena,
            int minX,
            int minZ,
            int maxX,
            int maxZ
    ) {
        public RiskLevel riskLevel() {
            if (containerBlocks > 0 || hasBeds || hasExistingArena || structureBlocks >= 25) {
                return RiskLevel.DANGER;
            }
            if (structureBlocks > 0 || entityCount > 0 || unloadedChunks > 0) {
                return RiskLevel.CAUTION;
            }
            return RiskLevel.SAFE;
        }
    }

    private ArenaSiteValidator() {}

    public static ValidationReport scan(ServerLevel level, BlockPos stakePos, Direction facing, ArenaType type) {
        BlockPos centerGround = stakePos.below();
        boolean[][] mask = type.getFootprintMask();
        int halfX = type.getHalfX();
        int halfZ = type.getHalfZ();

        int structureBlocks = 0;
        int containerBlocks = 0;
        boolean hasBeds = false;
        boolean hasExistingArena = false;

        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;

        Set<Long> unloadedChunkKeys = new HashSet<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int lx = -halfX; lx <= halfX; lx++) {
            for (int lz = -halfZ; lz <= halfZ; lz++) {
                if (!mask[lx + halfX][lz + halfZ]) {
                    continue;
                }

                BlockPos colWorld = GrandPrixArenaLayout.toWorld(centerGround, lx, 0, lz, facing);
                int wx = colWorld.getX();
                int wz = colWorld.getZ();
                if (wx < minX) minX = wx;
                if (wx > maxX) maxX = wx;
                if (wz < minZ) minZ = wz;
                if (wz > maxZ) maxZ = wz;

                if (!level.isLoaded(colWorld)) {
                    long chunkKey = (((long) (wx >> 4)) << 32) ^ ((wz >> 4) & 0xFFFFFFFFL);
                    unloadedChunkKeys.add(chunkKey);
                    continue;
                }

                for (int ly = SCAN_MIN_Y_OFFSET; ly <= SCAN_MAX_Y_OFFSET; ly++) {
                    cursor.set(wx, centerGround.getY() + ly, wz);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }

                    Block block = state.getBlock();
                    if (block instanceof BedBlock) {
                        hasBeds = true;
                        containerBlocks++;
                        continue;
                    }
                    if (block instanceof ArenaSiteBlock || block instanceof RacePodiumBlock
                            || block instanceof HotWheelsTrackBlock || block instanceof AsphaltRoadBlock) {
                        hasExistingArena = true;
                        structureBlocks++;
                        continue;
                    }
                    if (isHighValueBaseBlock(state)) {
                        containerBlocks++;
                        continue;
                    }
                    if (isPlayerBuiltStructureBlock(state)) {
                        structureBlocks++;
                    }
                }
            }
        }

        if (minX == Integer.MAX_VALUE) {
            minX = maxX = centerGround.getX();
            minZ = maxZ = centerGround.getZ();
        }

        AABB searchBox = new AABB(
                minX, centerGround.getY() + SCAN_MIN_Y_OFFSET, minZ,
                maxX + 1.0, centerGround.getY() + SCAN_MAX_Y_OFFSET + 2.0, maxZ + 1.0
        );
        List<Entity> notableEntities = level.getEntities((Entity) null, searchBox, ArenaSiteValidator::isNotableEntity);

        return new ValidationReport(
                structureBlocks,
                containerBlocks,
                notableEntities.size(),
                unloadedChunkKeys.size(),
                hasBeds,
                hasExistingArena,
                minX,
                minZ,
                maxX,
                maxZ
        );
    }

    /**
     * Spawns a visible ring of colored particles along the outer perimeter of the organic arena footprint
     * so the player can visually verify where the stadium edge lands before confirming.
     */
    public static void spawnFootprintPreviewParticles(ServerLevel level, BlockPos stakePos, Direction facing,
                                                      ArenaType type, RiskLevel risk) {
        BlockPos centerGround = stakePos.below();
        boolean[][] mask = type.getFootprintMask();
        int halfX = type.getHalfX();
        int halfZ = type.getHalfZ();
        int w = mask.length;
        int d = mask[0].length;

        Vector3f color = switch (risk) {
            case SAFE -> new Vector3f(0.15F, 0.95F, 0.35F);
            case CAUTION -> new Vector3f(1.0F, 0.78F, 0.12F);
            case DANGER -> new Vector3f(1.0F, 0.18F, 0.18F);
        };
        DustParticleOptions dust = new DustParticleOptions(color, 1.8F);

        int step = (type == ArenaType.MEGA_CIRCUIT) ? 2 : 1;
        for (int gx = 0; gx < w; gx += step) {
            for (int gz = 0; gz < d; gz += step) {
                if (!mask[gx][gz]) {
                    continue;
                }
                boolean isEdge = gx == 0 || gx == w - 1 || gz == 0 || gz == d - 1
                        || !mask[gx - 1][gz] || !mask[gx + 1][gz]
                        || !mask[gx][gz - 1] || !mask[gx][gz + 1];
                if (!isEdge) {
                    continue;
                }
                int lx = gx - halfX;
                int lz = gz - halfZ;
                BlockPos worldPos = GrandPrixArenaLayout.toWorld(centerGround, lx, 1, lz, facing);
                if (!level.isLoaded(worldPos)) {
                    continue;
                }
                level.sendParticles(dust,
                        worldPos.getX() + 0.5, worldPos.getY() + 0.6, worldPos.getZ() + 0.5,
                        2, 0.1, 0.4, 0.1, 0.0);
            }
        }
    }

    private static boolean isNotableEntity(Entity entity) {
        return entity instanceof Villager
                || (entity instanceof TamableAnimal tame && tame.isTame())
                || entity instanceof ArmorStand
                || entity instanceof ItemFrame
                || entity instanceof Painting
                || entity instanceof RcCarEntity
                || entity instanceof CardedDisplayEntity;
    }

    private static boolean isHighValueBaseBlock(BlockState state) {
        if (state.hasBlockEntity()) {
            // Chests, barrels, furnaces, shulkers, enchanting tables, signs, RC Stalls, RC Glass Cases, etc.
            return true;
        }
        Block block = state.getBlock();
        if (block instanceof BedBlock
                || block instanceof TrophyBlock
                || block instanceof CraftingTableBlock
                || block instanceof AnvilBlock
                || block instanceof Portal
                || block == Blocks.ENDER_CHEST
                || block == Blocks.RESPAWN_ANCHOR
                || block == Blocks.LODESTONE
                || block == Blocks.GRINDSTONE
                || block == Blocks.SMITHING_TABLE
                || block == Blocks.CARTOGRAPHY_TABLE
                || block == Blocks.FLETCHING_TABLE
                || block == Blocks.LOOM
                || block == Blocks.STONECUTTER
                || block == Blocks.COMPOSTER
                || block == Blocks.CAULDRON
                || block == Blocks.WATER_CAULDRON
                || block == Blocks.LAVA_CAULDRON
                || block == Blocks.POWDER_SNOW_CAULDRON) {
            return true;
        }
        return state.is(BlockTags.BEDS) || state.is(BlockTags.SHULKER_BOXES);
    }

    private static boolean isPlayerBuiltStructureBlock(BlockState state) {
        Block block = state.getBlock();
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        if (RcHotWheelsMod.MODID.equals(key.getNamespace())) {
            return true;
        }

        if (state.is(BlockTags.PLANKS)
                || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.WOOL)
                || state.is(BlockTags.WOOL_CARPETS)
                || state.is(BlockTags.TERRACOTTA)
                || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.WALLS)
                || state.is(BlockTags.RAILS)
                || state.is(BlockTags.BANNERS)
                || state.is(BlockTags.CANDLES)
                || state.is(BlockTags.IMPERMEABLE)) {
            return true;
        }

        if (block instanceof StairBlock
                || block instanceof SlabBlock
                || block instanceof FenceBlock
                || block instanceof FenceGateBlock
                || block instanceof WallBlock
                || block instanceof DoorBlock
                || block instanceof TrapDoorBlock
                || block instanceof IronBarsBlock
                || block instanceof LanternBlock
                || block instanceof TorchBlock
                || block instanceof RailBlock) {
            return true;
        }

        String path = key.getPath();
        return path.contains("brick")
                || path.contains("concrete")
                || path.contains("glass")
                || path.contains("polished_")
                || path.contains("smooth_")
                || path.contains("cut_")
                || path.contains("chiseled_")
                || path.contains("quartz")
                || path.contains("copper")
                || path.contains("bookshelf")
                || path.contains("ladder")
                || path.contains("scaffolding")
                || path.contains("redstone")
                || path.contains("piston")
                || path.contains("observer")
                || path.contains("lamp")
                || path.equals("cobblestone")
                || path.equals("mossy_cobblestone")
                || path.equals("cobbled_deepslate")
                || path.equals("iron_block")
                || path.equals("gold_block")
                || path.equals("diamond_block")
                || path.equals("emerald_block")
                || path.equals("netherite_block")
                || path.equals("lapis_block");
    }
}
