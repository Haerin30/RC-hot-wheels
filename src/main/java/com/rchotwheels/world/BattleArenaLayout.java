package com.rchotwheels.world;

import com.rchotwheels.block.BattlePodiumBlock;
import com.rchotwheels.block.MilitaryStallBlock;
import com.rchotwheels.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates a fortified 57x57 RC Military Tank & SPAA Battle Arena:
 * - Octagonal armored perimeter blast wall + catch-fencing + 8 Watchtower Floodlights + recessed anti-mob lighting grid
 * - Central Drive-Through Command Ruins + 4 Corner Sandbag/Concrete Cover Bunkers + mid-field hull-down barriers
 * - Asphalt/Stone combat lanes + North Military Supply Camp (RC Military Stall + Battle Command Podium under camo canopy!)
 */
public final class BattleArenaLayout {
    public static final int HALF_X = 28; // 57 blocks wide (-28..+28)
    public static final int HALF_Z = 28; // 57 blocks deep (-28..+28)

    private static volatile boolean[][] cachedMask;

    private BattleArenaLayout() {}

    public static boolean[][] getFootprintMask() {
        boolean[][] mask = cachedMask;
        if (mask != null) return mask;

        int size = HALF_X * 2 + 1;
        boolean[][] computed = new boolean[size][size];
        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                // Clean octagonal fortress battleground (chamfered corners, not a boring plain square!)
                boolean inside = (Math.abs(lx) + Math.abs(lz)) <= 45;
                computed[lx + HALF_X][lz + HALF_Z] = inside;
            }
        }
        cachedMask = computed;
        return computed;
    }

    public static List<Vec3> getBattleSpawnPoints(BlockPos centerGround, Direction facing) {
        int[][] local = {
                {-17, -15}, // NW Sector
                { 17, -15}, // NE Sector
                { 17,  17}, // SE Sector
                {-17,  17}, // SW Sector
                {  0, -18}, // North Mid
                { 19,   1}, // East Mid
                {  0,  20}, // South Mid
                {-19,   1}  // West Mid
        };
        List<Vec3> out = new ArrayList<>(local.length);
        for (int[] p : local) {
            BlockPos bp = GrandPrixArenaLayout.toWorld(centerGround, p[0], 1, p[1], facing);
            out.add(new Vec3(bp.getX() + 0.5, bp.getY() + 0.08, bp.getZ() + 0.5));
        }
        return out;
    }

    public static List<Vec3> getPatrolPoints(BlockPos centerGround, Direction facing) {
        int[][] local = {
                {-14, -14}, {  0, -16}, { 14, -14},
                { 16,   0}, { 14,  14}, {  0,  16},
                {-14,  14}, {-16,   0}
        };
        List<Vec3> out = new ArrayList<>(local.length);
        for (int[] p : local) {
            BlockPos bp = GrandPrixArenaLayout.toWorld(centerGround, p[0], 1, p[1], facing);
            out.add(new Vec3(bp.getX() + 0.5, bp.getY() + 0.08, bp.getZ() + 0.5));
        }
        return out;
    }

    /**
     * Tactical hide, ambush, and flanking spots tucked behind bunkers, ruined walls,
     * supply depots, and central fortress corridors — used by TankTacticalAi instead of looping in circles!
     */
    public static List<Vec3> getTacticalCoverSpots(BlockPos centerGround, Direction facing) {
        int[][] local = {
                {-11, -12}, { 11, -12}, {-11,  13}, { 11,  13}, // Behind the 4 sandbag bunkers
                {  0, -13}, {  0,  14}, {-14,   1}, { 14,   1}, // Behind the 4 ruined roadblock walls
                {-18,  -9}, { 18,  -9}, {-18,  10}, { 18,  10}, // Beside the 4 outer crate depots
                { -3,  -3}, {  3,  -3}, { -3,   3}, {  3,   3}, // Inside central fortress ambush corners
                { -8,  -6}, {  8,  -6}, { -8,   7}, {  8,   7}  // Mid-field flanking lanes
        };
        List<Vec3> out = new ArrayList<>(local.length);
        for (int[] p : local) {
            BlockPos bp = GrandPrixArenaLayout.toWorld(centerGround, p[0], 1, p[1], facing);
            out.add(new Vec3(bp.getX() + 0.5, bp.getY() + 0.08, bp.getZ() + 0.5));
        }
        return out;
    }

    public static List<GrandPrixArenaLayout.Placement> generate(BlockPos centerGround, Direction facing) {
        boolean[][] mask = getFootprintMask();
        int size = HALF_X * 2 + 1;

        List<GrandPrixArenaLayout.Placement> clearing = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> foundation = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> floorList = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> wallsAndCover = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> landmarks = new ArrayList<>();

        // Phase 1: Clear airspace inside octagonal battlefield (y = 0..7)
        for (int y = 7; y >= 0; y--) {
            for (int lx = -HALF_X; lx <= HALF_X; lx++) {
                for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                    if (!mask[lx + HALF_X][lz + HALF_Z]) continue;
                    if (lx == 0 && lz == 0 && y == 1) continue; // Keep stake until done
                    clearing.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, y, lz, facing),
                            Blocks.AIR.defaultBlockState(), true));
                }
            }
        }

        // Phase 2: Solid foundation (y = -1)
        BlockState baseStone = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                if (!mask[lx + HALF_X][lz + HALF_Z]) continue;
                foundation.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, lx, -1, lz, facing),
                        baseStone, false));
            }
        }

        // Phase 3: Tactical Battlefield Surface (y = 0) with recessed anti-mob SEA_LANTERN lighting grid!
        BlockState asphalt = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState darkRoad = Blocks.CYAN_TERRACOTTA.defaultBlockState();
        BlockState dirt = Blocks.COARSE_DIRT.defaultBlockState();
        BlockState sand = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        BlockState hazard = Blocks.YELLOW_CONCRETE.defaultBlockState();
        BlockState lantern = Blocks.SEA_LANTERN.defaultBlockState();

        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                if (!mask[lx + HALF_X][lz + HALF_Z]) continue;

                BlockState tile;
                if (Math.floorMod(lx, 6) == 0 && Math.floorMod(lz, 6) == 0) {
                    tile = lantern; // Full mob-proof floor lighting grid!
                } else if (Math.abs(lx) <= 2 || Math.abs(lz) <= 2) {
                    // Main cross-axis armored combat lanes
                    tile = ((lx + lz) & 1) == 0 ? asphalt : darkRoad;
                } else if (Math.abs(lx) == 15 || Math.abs(lz) == 15) {
                    // Perimeter tactical patrol ring
                    tile = ((lx + lz) % 4 == 0) ? hazard : asphalt;
                } else if (((lx * 7 + lz * 13) & 7) == 0) {
                    tile = sand;
                } else {
                    tile = dirt;
                }
                floorList.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, lx, 0, lz, facing),
                        tile, false));
            }
        }

        // Phase 4: Armored Perimeter Blast Walls + Watchtower Floodlights + Tactical Cover Bunkers!
        BlockState wallBrick = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState wallTrim = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState sandbag = Blocks.SANDSTONE_WALL.defaultBlockState();
        BlockState sandbagSolid = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
        BlockState ironFence = Blocks.IRON_BARS.defaultBlockState();

        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                int gx = lx + HALF_X;
                int gz = lz + HALF_Z;
                if (!mask[gx][gz]) continue;

                boolean edge = gx == 0 || gx == size - 1 || gz == 0 || gz == size - 1
                        || !mask[gx - 1][gz] || !mask[gx + 1][gz]
                        || !mask[gx][gz - 1] || !mask[gx][gz + 1];
                if (edge) {
                    boolean lightPillar = (Math.floorMod(lx + lz, 9) == 0);
                    wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, 1, lz, facing),
                            lightPillar ? lantern : wallBrick, false));
                    wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, 2, lz, facing),
                            wallTrim, false));
                    wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, 3, lz, facing),
                            ironFence, false));
                }
            }
        }

        // 8 Tall Military Watchtower Floodlights around perimeter!
        int[][] towers = {
                {-26, -16}, { 26, -16}, { 26,  16}, {-26,  16},
                {-16, -26}, { 16, -26}, { 16,  26}, {-16,  26}
        };
        for (int[] t : towers) {
            for (int y = 1; y <= 6; y++) {
                landmarks.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, t[0], y, t[1], facing),
                        y <= 2 ? wallBrick : ironFence, false));
            }
            landmarks.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, t[0], 7, t[1], facing),
                    lantern, false));
        }

        // Central Drive-Through Command Ruins (4 armored L-pillars around center so tanks can drive through & ambush!)
        int[][] centerPillars = {
                {-5, -5}, {-4, -5}, {-5, -4},
                { 5, -5}, { 4, -5}, { 5, -4},
                {-5,  5}, {-4,  5}, {-5,  4},
                { 5,  5}, { 4,  5}, { 5,  4}
        };
        for (int[] p : centerPillars) {
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, p[0], 1, p[1], facing), wallBrick, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, p[0], 2, p[1], facing),
                    (Math.abs(p[0]) == 5 && Math.abs(p[1]) == 5) ? lantern : wallTrim, false));
        }

        // 4 Tactical Mid-Field Sandbag Cover Bunkers (low 1-block hull-down cover around quadrants!)
        int[][] bunkerCenters = {{-11, -9}, {11, -9}, {-11, 10}, {11, 10}};
        for (int[] bc : bunkerCenters) {
            for (int dx = -2; dx <= 2; dx++) {
                wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, bc[0] + dx, 1, bc[1], facing),
                        Math.abs(dx) == 2 ? sandbagSolid : sandbag, false));
            }
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, bc[0] - 2, 1, bc[1] + (bc[1] < 0 ? 1 : -1), facing),
                    sandbag, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, bc[0] + 2, 1, bc[1] + (bc[1] < 0 ? 1 : -1), facing),
                    sandbag, false));
        }

        // 4 Ruined Urban Concrete/Brick Cover Walls along the cross-lanes (1-2 blocks tall, leaving wide flanking alleys!)
        BlockState ruinedBrick = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
        BlockState mossyBrick = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState lowSlab = Blocks.STONE_BRICK_SLAB.defaultBlockState();
        BlockState tankTrapBase = Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState();
        BlockState crateBarrel = Blocks.BARREL.defaultBlockState();
        BlockState ammoCrate = Blocks.GREEN_TERRACOTTA.defaultBlockState();

        // North & South roadblock ruins (x = -2..2 at z = -10 and z = 11)
        for (int rz : new int[]{-10, 11}) {
            for (int dx = -2; dx <= 2; dx++) {
                wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, dx, 1, rz, facing),
                        (Math.abs(dx) == 1) ? mossyBrick : ruinedBrick, false));
                if (Math.abs(dx) != 0) {
                    wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, dx, 2, rz, facing),
                            Math.abs(dx) == 2 ? ruinedBrick : lowSlab, false));
                }
            }
        }
        // West & East roadblock ruins (z = -1..3 at x = -11 and x = 11)
        for (int rx : new int[]{-11, 11}) {
            for (int dz = -1; dz <= 3; dz++) {
                wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, rx, 1, dz, facing),
                        (dz == 0 || dz == 2) ? mossyBrick : ruinedBrick, false));
                if (dz != 1) {
                    wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, rx, 2, dz, facing),
                            (dz == -1 || dz == 3) ? ruinedBrick : lowSlab, false));
                }
            }
        }

        // 8 Staggered Concrete/Iron Anti-Tank Trap Barricades (Czech-hedgehog style obstacles!)
        int[][] tankTraps = {
                {-7, -15}, { 7, -15}, {-7,  16}, { 7,  16},
                {-16, -6}, {16, -6},  {-16,  7}, {16,  7}
        };
        for (int[] trap : tankTraps) {
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, trap[0], 1, trap[1], facing), tankTrapBase, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, trap[0], 2, trap[1], facing), ironFence, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, trap[0] + (trap[0] < 0 ? 1 : -1), 1, trap[1], facing),
                    sandbag, false));
        }

        // 4 Outer Military Supply Crate & Barrel Cover Depots (great ambush cover along the flanks!)
        int[][] depots = {{-21, -8}, {21, -8}, {-21, 9}, {21, 9}};
        for (int[] dep : depots) {
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, dep[0], 1, dep[1], facing), ammoCrate, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, dep[0], 2, dep[1], facing), crateBarrel, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, dep[0], 1, dep[1] + 1, facing), crateBarrel, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, dep[0] + (dep[0] < 0 ? 1 : -1), 1, dep[1], facing),
                    sandbagSolid, false));
        }

        // 4 Inner-Ring Low Sandbag Firing Trenches framing the central courtyard!
        int[][] innerCover = {{-7, -2}, {7, -2}, {-7, 3}, {7, 3}};
        for (int[] ic : innerCover) {
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, ic[0], 1, ic[1], facing), sandbagSolid, false));
            wallsAndCover.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, ic[0], 1, ic[1] + (ic[1] < 0 ? -1 : 1), facing),
                    sandbag, false));
        }

        // Phase 5: North Military Command Camp (RC Military Stall + Battle Command Podium under olive camo canopy!)
        Direction campFront = GrandPrixArenaLayout.rotateDir(Direction.SOUTH, facing);
        landmarks.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, -3, 1, -24, facing),
                ModBlocks.MILITARY_STALL.get().defaultBlockState().setValue(MilitaryStallBlock.FACING, campFront), false));
        landmarks.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, 3, 1, -24, facing),
                ModBlocks.BATTLE_PODIUM.get().defaultBlockState().setValue(BattlePodiumBlock.FACING, campFront), false));

        // Camp canopy posts & green/brown camo roof
        for (int y = 1; y <= 3; y++) {
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, -6, y, -25, facing), Blocks.DARK_OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround,  6, y, -25, facing), Blocks.DARK_OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, -6, y, -22, facing), Blocks.DARK_OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround,  6, y, -22, facing), Blocks.DARK_OAK_FENCE.defaultBlockState(), false));
        }
        for (int lx = -6; lx <= 6; lx++) {
            for (int lz = -25; lz <= -22; lz++) {
                BlockState camo = ((lx + lz) & 1) == 0
                        ? Blocks.GREEN_WOOL.defaultBlockState()
                        : Blocks.BROWN_WOOL.defaultBlockState();
                landmarks.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, lx, 4, lz, facing), camo, false));
            }
        }
        landmarks.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, 0, 3, -24, facing), Blocks.LANTERN.defaultBlockState(), false));

        List<GrandPrixArenaLayout.Placement> all = new ArrayList<>(
                clearing.size() + foundation.size() + floorList.size() + wallsAndCover.size() + landmarks.size());
        all.addAll(clearing);
        all.addAll(foundation);
        all.addAll(floorList);
        all.addAll(wallsAndCover);
        all.addAll(landmarks);
        return all;
    }
}
