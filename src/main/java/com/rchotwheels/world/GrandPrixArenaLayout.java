package com.rchotwheels.world;

import com.rchotwheels.block.AsphaltRoadBlock;
import com.rchotwheels.block.HotWheelsTrackBlock;
import com.rchotwheels.block.RcGlassCaseBlock;
import com.rchotwheels.block.RcStallBlock;
import com.rchotwheels.block.TrackBoostPadBlock;
import com.rchotwheels.block.TrackRampBlock;
import com.rchotwheels.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Generates an ordered, build-phase block list for a 27x27 Hot Wheels Grand Prix Stadium:
 * - Solid flat foundation pad (y = -1) & cleared airspace (y = 0..7)
 * - 3-block-wide Racing Asphalt circuit loop around the stadium perimeter
 * - Checkered Start/Finish line + Start/Finish Gantry Archway with glowing lights
 * - Back straightaway Hot Wheels Orange Track lane + twin motorized Turbo Boosters
 * - Center Stunt Park infield with dual Hot Wheels Stunt Jump Ramps & landing zones
 * - Pit Lane pavilion with built-in RC Hot Wheels Stall & 2x RC Glass Display Cases
 * - Spectator bleachers, racing barrier walls, and 4 corner floodlight towers!
 */
public final class GrandPrixArenaLayout {
    public static final int HALF_SIZE = 13; // 27x27 footprint (-13..+13)

    public record Placement(BlockPos worldPos, BlockState state, boolean isClearing) {}

    private GrandPrixArenaLayout() {}

    public static List<Placement> generate(BlockPos centerGround, Direction facing) {
        List<Placement> clearing = new ArrayList<>();
        List<Placement> foundation = new ArrayList<>();
        List<Placement> trackAndTurf = new ArrayList<>();
        List<Placement> propsAndWalls = new ArrayList<>();
        List<Placement> landmarks = new ArrayList<>();

        // Phase 1: Clear airspace (y = 0..7, skipping the center stake at (0, 1, 0) until finish)
        for (int y = 7; y >= 0; y--) {
            for (int lx = -HALF_SIZE; lx <= HALF_SIZE; lx++) {
                for (int lz = -HALF_SIZE; lz <= HALF_SIZE; lz++) {
                    if (lx == 0 && lz == 0 && y == 1) {
                        continue; // Keep construction stake intact while building
                    }
                    clearing.add(new Placement(toWorld(centerGround, lx, y, lz, facing), Blocks.AIR.defaultBlockState(), true));
                }
            }
        }

        // Phase 2: Flat stone-brick foundation pad under the entire 27x27 stadium (y = -1)
        for (int lx = -HALF_SIZE; lx <= HALF_SIZE; lx++) {
            for (int lz = -HALF_SIZE; lz <= HALF_SIZE; lz++) {
                foundation.add(new Placement(toWorld(centerGround, lx, -1, lz, facing), Blocks.STONE_BRICKS.defaultBlockState(), false));
            }
        }

        // Phase 3: Ground floor (y = 0) — 3-wide Asphalt Circuit + Start/Finish Line + Infield Turf & Aprons
        BlockState asphaltNS = ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                .setValue(AsphaltRoadBlock.FACING, rotateDir(Direction.NORTH, facing));
        BlockState asphaltEW = ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                .setValue(AsphaltRoadBlock.FACING, rotateDir(Direction.EAST, facing));
        BlockState tarmacPlain = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState turf = Blocks.GREEN_CONCRETE.defaultBlockState();
        BlockState turfLight = Blocks.LIME_CONCRETE.defaultBlockState();
        BlockState concreteApron = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState pitFloor = Blocks.POLISHED_ANDESITE.defaultBlockState();

        for (int lx = -HALF_SIZE; lx <= HALF_SIZE; lx++) {
            for (int lz = -HALF_SIZE; lz <= HALF_SIZE; lz++) {
                int ax = Math.abs(lx);
                int az = Math.abs(lz);

                BlockState floor;
                if (ax >= 12 || az >= 12) {
                    // Perimeter wall & bleacher apron
                    floor = concreteApron;
                } else if (ax == 11 || az == 11) {
                    // Red/white outer apex safety runoff
                    floor = ((lx + lz) & 1) == 0 ? Blocks.RED_CONCRETE.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
                } else if ((az >= 8 && az <= 10 && ax <= 10) || (ax >= 8 && ax <= 10 && az <= 10)) {
                    // 3-block-wide Grand Prix Racing Asphalt Circuit!
                    if (lz >= -10 && lz <= -8 && lx == 0) {
                        // Iconic Checkered Start/Finish Line on the Front Straight!
                        floor = ((lx + lz) & 1) == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
                    } else if (ax >= 8 && az >= 8) {
                        // Sweeping smooth tarmac corners
                        floor = tarmacPlain;
                    } else if (az >= 8) {
                        // Front & back horizontal straightaways (East-West)
                        floor = asphaltEW;
                    } else {
                        // Left & right vertical straightaways (North-South)
                        floor = asphaltNS;
                    }
                } else if (ax == 7 || az == 7) {
                    // Inner red-and-white Formula 1 apex curbing!
                    floor = ((lx + lz) & 1) == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.RED_CONCRETE.defaultBlockState();
                } else if (lz >= -6 && lz <= -3 && lx >= -3 && lx <= 3) {
                    // Pit Lane Showroom Pad
                    floor = pitFloor;
                } else if (lz >= 0 && lz <= 4 && lx >= -6 && lx <= 6) {
                    // Central Stunt Park Runway Pad
                    floor = tarmacPlain;
                } else {
                    // Striped stadium grass turf infield
                    floor = (lx & 1) == 0 ? turf : turfLight;
                }

                trackAndTurf.add(new Placement(toWorld(centerGround, lx, 0, lz, facing), floor, false));
            }
        }

        // Phase 4A: Back Straightaway Hot Wheels Orange Track Express Lane + Twin Turbo Boosters (y = 1, z = +9)
        Direction backFlow = rotateDir(Direction.WEST, facing);
        BlockState orangeTrackBack = ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState()
                .setValue(HotWheelsTrackBlock.FACING, backFlow);
        BlockState boosterBack = ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState()
                .setValue(TrackBoostPadBlock.FACING, backFlow);

        for (int lx = -7; lx <= 7; lx++) {
            BlockState piece = (lx == 4 || lx == -3) ? boosterBack : orangeTrackBack;
            propsAndWalls.add(new Placement(toWorld(centerGround, lx, 1, 9, facing), piece, false));
        }

        // Front Straightaway Turbo Booster right after Start/Finish (facing EAST clockwise)
        Direction frontFlow = rotateDir(Direction.EAST, facing);
        propsAndWalls.add(new Placement(
                toWorld(centerGround, 4, 1, -9, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, frontFlow),
                false
        ));

        // Phase 4B: Infield Stunt Jump Park (y = 1, z = +2) — Dual opposing Stunt Ramps + Boosters!
        Direction stuntEast = rotateDir(Direction.EAST, facing);
        Direction stuntWest = rotateDir(Direction.WEST, facing);
        propsAndWalls.add(new Placement(toWorld(centerGround, -5, 1, 2, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, stuntEast), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, -4, 1, 2, facing),
                ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntEast), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, -3, 1, 2, facing),
                ModBlocks.TRACK_RAMP.get().defaultBlockState().setValue(TrackRampBlock.FACING, stuntEast), false));
        // Landing orange track strip & return ramp!
        propsAndWalls.add(new Placement(toWorld(centerGround, 3, 1, 2, facing),
                ModBlocks.TRACK_RAMP.get().defaultBlockState().setValue(TrackRampBlock.FACING, stuntWest), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, 4, 1, 2, facing),
                ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntWest), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, 5, 1, 2, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, stuntWest), false));

        // Phase 4C: Outer Racing Barriers & Spectator Bleachers!
        for (int i = -HALF_SIZE; i <= HALF_SIZE; i++) {
            boolean isCorner = Math.abs(i) >= 12;
            BlockState barrierLow = (Math.abs(i) % 3 == 0)
                    ? Blocks.ORANGE_CONCRETE.defaultBlockState()
                    : Blocks.WHITE_CONCRETE.defaultBlockState();

            // North & South outer walls (z = -13, z = +13)
            propsAndWalls.add(new Placement(toWorld(centerGround, i, 1, -HALF_SIZE, facing), barrierLow, false));
            propsAndWalls.add(new Placement(toWorld(centerGround, i, 1, HALF_SIZE, facing), barrierLow, false));
            if (!isCorner) {
                propsAndWalls.add(new Placement(toWorld(centerGround, i, 2, -HALF_SIZE, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                // Grandstand Bleacher tiers along South backstretch!
                propsAndWalls.add(new Placement(toWorld(centerGround, i, 1, 12, facing),
                        Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, rotateDir(Direction.SOUTH, facing)), false));
                propsAndWalls.add(new Placement(toWorld(centerGround, i, 2, HALF_SIZE, facing),
                        Blocks.SMOOTH_RED_SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, rotateDir(Direction.SOUTH, facing)), false));
            }

            // West & East outer walls (x = -13, x = +13)
            if (Math.abs(i) < HALF_SIZE) {
                propsAndWalls.add(new Placement(toWorld(centerGround, -HALF_SIZE, 1, i, facing), barrierLow, false));
                propsAndWalls.add(new Placement(toWorld(centerGround, HALF_SIZE, 1, i, facing), barrierLow, false));
                if (!isCorner) {
                    propsAndWalls.add(new Placement(toWorld(centerGround, -HALF_SIZE, 2, i, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                    propsAndWalls.add(new Placement(toWorld(centerGround, HALF_SIZE, 2, i, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                }
            }
        }

        // Phase 5A: Iconic Checkered Start / Finish Archway spanning the Front Straight (x = 0, z = -11..-7)!
        for (int y = 1; y <= 4; y++) {
            BlockState pillar = (y % 2 == 1) ? Blocks.BLACK_CONCRETE.defaultBlockState() : Blocks.ORANGE_CONCRETE.defaultBlockState();
            landmarks.add(new Placement(toWorld(centerGround, 0, y, -11, facing), pillar, false));
            landmarks.add(new Placement(toWorld(centerGround, 0, y, -7, facing), pillar, false));
        }
        for (int lz = -11; lz <= -7; lz++) {
            BlockState banner = (Math.abs(lz) % 2 == 0) ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
            landmarks.add(new Placement(toWorld(centerGround, 0, 5, lz, facing), banner, false));
            landmarks.add(new Placement(toWorld(centerGround, 0, 6, lz, facing), Blocks.ORANGE_CONCRETE.defaultBlockState(), false));
            if (lz == -10 || lz == -9 || lz == -8) {
                landmarks.add(new Placement(toWorld(centerGround, 0, 4, lz, facing), Blocks.SEA_LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5B: 4 Corner Stadium Floodlight Towers (x = +-12, z = +-12)!
        int[][] corners = {{-12, -12}, {12, -12}, {-12, 12}, {12, 12}};
        for (int[] c : corners) {
            int cx = c[0];
            int cz = c[1];
            landmarks.add(new Placement(toWorld(centerGround, cx, 1, cz, facing), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), false));
            for (int y = 2; y <= 5; y++) {
                landmarks.add(new Placement(toWorld(centerGround, cx, y, cz, facing), Blocks.IRON_BARS.defaultBlockState(), false));
            }
            landmarks.add(new Placement(toWorld(centerGround, cx, 6, cz, facing), Blocks.SEA_LANTERN.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, cx, 7, cz, facing), Blocks.ORANGE_CARPET.defaultBlockState(), false));
        }

        // Phase 5C: Pit Lane Hobby Pavilion (built-in RC Hot Wheels Stall + 2 Glass Display Cases!)
        Direction pitFront = rotateDir(Direction.NORTH, facing);
        landmarks.add(new Placement(
                toWorld(centerGround, 0, 1, -4, facing),
                ModBlocks.RC_STALL.get().defaultBlockState().setValue(RcStallBlock.FACING, pitFront),
                false
        ));
        landmarks.add(new Placement(
                toWorld(centerGround, -2, 1, -4, facing),
                ModBlocks.RC_GLASS_CASE.get().defaultBlockState().setValue(RcGlassCaseBlock.FACING, pitFront),
                false
        ));
        landmarks.add(new Placement(
                toWorld(centerGround, 2, 1, -4, facing),
                ModBlocks.RC_GLASS_CASE.get().defaultBlockState().setValue(RcGlassCaseBlock.FACING, pitFront),
                false
        ));
        // Pit Canopy posts & striped orange/white awning roof
        for (int y = 1; y <= 3; y++) {
            landmarks.add(new Placement(toWorld(centerGround, -3, y, -5, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, 3, y, -5, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, -3, y, -3, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, 3, y, -3, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
        }
        for (int lx = -3; lx <= 3; lx++) {
            for (int lz = -5; lz <= -3; lz++) {
                BlockState roof = (Math.abs(lx) % 2 == 0) ? Blocks.ORANGE_WOOL.defaultBlockState() : Blocks.WHITE_WOOL.defaultBlockState();
                landmarks.add(new Placement(toWorld(centerGround, lx, 4, lz, facing), roof, false));
            }
        }
        landmarks.add(new Placement(toWorld(centerGround, 0, 3, -5, facing), Blocks.LANTERN.defaultBlockState(), false));

        List<Placement> all = new ArrayList<>(clearing.size() + foundation.size() + trackAndTurf.size() + propsAndWalls.size() + landmarks.size());
        all.addAll(clearing);
        all.addAll(foundation);
        all.addAll(trackAndTurf);
        all.addAll(propsAndWalls);
        all.addAll(landmarks);
        return all;
    }

    public static BlockPos toWorld(BlockPos center, int localX, int localY, int localZ, Direction facing) {
        return switch (facing) {
            case SOUTH -> center.offset(-localX, localY, -localZ);
            case EAST -> center.offset(-localZ, localY, localX);
            case WEST -> center.offset(localZ, localY, -localX);
            default -> center.offset(localX, localY, localZ);
        };
    }

    public static Direction rotateDir(Direction localDir, Direction facing) {
        if (!localDir.getAxis().isHorizontal()) {
            return localDir;
        }
        int steps = switch (facing) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
        Direction out = localDir;
        for (int i = 0; i < steps; i++) {
            out = out.getClockWise();
        }
        return out;
    }
}
