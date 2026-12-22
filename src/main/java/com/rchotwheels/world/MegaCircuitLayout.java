package com.rchotwheels.world;

import com.rchotwheels.block.AsphaltRoadBlock;
import com.rchotwheels.block.HotWheelsTrackBlock;
import com.rchotwheels.block.RacePodiumBlock;
import com.rchotwheels.block.RcGlassCaseBlock;
import com.rchotwheels.block.RcStallBlock;
import com.rchotwheels.block.RoadShape;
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
 * Generates an epic, non-rectangular 101x101 World Championship Formula 1 / Hot Wheels Mega Circuit:
 * - 7-block-wide curved Racing Asphalt circuit driven by an 18-waypoint closed Catmull-Rom spline
 * - Long North Start/Finish Main Straight with F1 Grid Boxes, Towering Gantry Arch & Twin Grandstands
 * - Wide Turn 1 Monza Hairpin, Technical East Triple-Apex S-Curves, South-East Parabolica Sweeper,
 *   35-block South Hot Wheels Orange Track Express Lane + 5 Turbo Boosters, South-West Spoon Curve,
 *   and a Fast West Chicane!
 * - Organic curved perimeter walls, curved F1 apex curbs, gravel traps, 14 Stadium Floodlight Towers,
 *   Infield Mega Stunt Jump Park, Packed Ice Drift Practice Pad, and a Grand Pit Lane Showroom!
 */
public final class MegaCircuitLayout {
    public static final int HALF_X = 50; // 101 blocks wide (-50..+50)
    public static final int HALF_Z = 50; // 101 blocks deep (-50..+50)

    private static final double[][] WAYPOINTS = {
            {-24.0, -36.0}, // Front Main Straight start
            {  0.0, -36.0}, // Start/Finish Line & Towering Gantry Arch
            { 22.0, -36.0}, // Turn 1 braking zone
            { 39.0, -28.0}, // Turn 1 Monza-style wide hairpin entry
            { 42.0, -14.0}, // Turn 2 Hairpin exit
            { 28.0,  -4.0}, // Turn 3 East S-Curve 1 (inward apex)
            { 39.0,   9.0}, // Turn 4 East S-Curve 2 (outward sweeper)
            { 26.0,  22.0}, // Turn 5 East S-Curve 3 (inward technical bend)
            { 34.0,  34.0}, // Turn 6 South-East Parabolica bowl
            { 14.0,  38.0}, // South Mega Turbo Express Straight start
            { -6.0,  38.0}, // South Mega Turbo Express Straight mid
            {-24.0,  38.0}, // South Mega Turbo Express Straight end
            {-40.0,  30.0}, // Turn 7 South-West Spoon Curve entry
            {-43.0,  14.0}, // Turn 8 Spoon Curve wide apex
            {-30.0,   2.0}, // Turn 9 West Chicane inward apex
            {-41.0, -14.0}, // Turn 10 Fast North-West Sweeper
            {-37.0, -29.0}  // Final sweeping corner onto Main Straight
    };

    private static final int SAMPLES = 680;

    private static volatile boolean[][] cachedFootprintMask;

    private record SplinePoint(double x, double z, double tx, double tz, double curvature) {}

    private MegaCircuitLayout() {}

    /**
     * Returns the exact organic curved 101x101 stadium footprint mask [lx + HALF_X][lz + HALF_Z].
     */
    public static boolean[][] getFootprintMask() {
        boolean[][] mask = cachedFootprintMask;
        if (mask != null) {
            return mask;
        }
        List<SplinePoint> spline = sampleClosedSpline();
        int width = HALF_X * 2 + 1;
        int depth = HALF_Z * 2 + 1;
        boolean[][] computed = new boolean[width][depth];
        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                double minDistSqr = Double.MAX_VALUE;
                for (SplinePoint sp : spline) {
                    double dx = lx - sp.x;
                    double dz = lz - sp.z;
                    double d2 = dx * dx + dz * dz;
                    if (d2 < minDistSqr) {
                        minDistSqr = d2;
                    }
                }
                boolean insideLoop = isPointInsidePolygon(lx, lz, spline);
                computed[lx + HALF_X][lz + HALF_Z] = insideLoop || Math.sqrt(minDistSqr) <= 7.2;
            }
        }
        cachedFootprintMask = computed;
        return computed;
    }

    public static List<GrandPrixArenaLayout.Placement> generate(BlockPos centerGround, Direction facing) {
        List<SplinePoint> spline = sampleClosedSpline();

        int width = HALF_X * 2 + 1;
        int depth = HALF_Z * 2 + 1;
        boolean[][] inStadium = new boolean[width][depth];
        double[][] distGrid = new double[width][depth];
        int[][] nearestIdx = new int[width][depth];
        boolean[][] inInfield = new boolean[width][depth];

        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                int gx = lx + HALF_X;
                int gz = lz + HALF_Z;

                double minDistSqr = Double.MAX_VALUE;
                int best = 0;
                for (int i = 0; i < spline.size(); i++) {
                    SplinePoint sp = spline.get(i);
                    double dx = lx - sp.x;
                    double dz = lz - sp.z;
                    double d2 = dx * dx + dz * dz;
                    if (d2 < minDistSqr) {
                        minDistSqr = d2;
                        best = i;
                    }
                }
                double dist = Math.sqrt(minDistSqr);
                boolean insideLoop = isPointInsidePolygon(lx, lz, spline);

                distGrid[gx][gz] = dist;
                nearestIdx[gx][gz] = best;
                inInfield[gx][gz] = insideLoop;
                // Organic curved stadium envelope wrapping the 101x101 circuit!
                inStadium[gx][gz] = insideLoop || dist <= 7.2;
            }
        }

        List<GrandPrixArenaLayout.Placement> clearing = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> foundation = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> trackAndTurf = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> propsAndWalls = new ArrayList<>();
        List<GrandPrixArenaLayout.Placement> landmarks = new ArrayList<>();

        // Phase 1: Clear airspace inside the organic curved stadium footprint (y = 0..8)
        for (int y = 8; y >= 0; y--) {
            for (int lx = -HALF_X; lx <= HALF_X; lx++) {
                for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                    if (!inStadium[lx + HALF_X][lz + HALF_Z]) {
                        continue;
                    }
                    if (lx == 0 && lz == 0 && y == 1) {
                        continue;
                    }
                    clearing.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, y, lz, facing),
                            Blocks.AIR.defaultBlockState(), true));
                }
            }
        }

        // Phase 2: Solid flat stadium foundation pad (y = -1)
        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                if (!inStadium[lx + HALF_X][lz + HALF_Z]) {
                    continue;
                }
                foundation.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, lx, -1, lz, facing),
                        Blocks.STONE_BRICKS.defaultBlockState(), false));
            }
        }

        // Phase 3: 7-Block-Wide Curved Asphalt Circuit, Curbs, Gravel Traps, Drift Pad & Turf (y = 0)
        BlockState wideRoad = ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                .setValue(AsphaltRoadBlock.FACING, GrandPrixArenaLayout.rotateDir(Direction.NORTH, facing))
                .setValue(AsphaltRoadBlock.SHAPE, RoadShape.WIDE);
        BlockState turf = Blocks.GREEN_CONCRETE.defaultBlockState();
        BlockState turfLight = Blocks.LIME_CONCRETE.defaultBlockState();
        BlockState pitFloor = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState stuntFloor = Blocks.GRAY_CONCRETE.defaultBlockState();

        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                int gx = lx + HALF_X;
                int gz = lz + HALF_Z;
                if (!inStadium[gx][gz]) {
                    continue;
                }

                double dist = distGrid[gx][gz];
                SplinePoint nearest = spline.get(nearestIdx[gx][gz]);
                boolean isOuterEdge = isPerimeterCell(inStadium, gx, gz, width, depth);

                BlockState floor;
                if (isOuterEdge) {
                    floor = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
                } else if (dist <= 3.45) {
                    // Wide 7-block Formula 1 curved asphalt circuit!
                    if (lz >= -40 && lz <= -32 && lx == 0) {
                        // Wide Checkered Start/Finish Line across the North Main Straight!
                        floor = ((lx + lz) & 1) == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
                    } else if (lz >= -39 && lz <= -33 && (lx == -4 || lx == -8 || lx == -12) && Math.abs(lz + 36) == 2) {
                        // Crisp white F1 Starting Grid Boxes behind Start/Finish!
                        floor = Blocks.WHITE_CONCRETE.defaultBlockState();
                    } else if (dist <= 0.68) {
                        floor = pickRoadStateForSpline(nearest, facing);
                    } else {
                        floor = wideRoad;
                    }
                } else if (dist <= 4.45) {
                    // Curved red-and-white F1 apex rumble-strip curbs with recessed night LED lights!
                    if (Math.floorMod(lx + lz, 6) == 0 && Math.floorMod(lx, 2) == 0) {
                        floor = Blocks.SEA_LANTERN.defaultBlockState();
                    } else {
                        floor = ((lx + lz) & 1) == 0 ? Blocks.RED_CONCRETE.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
                    }
                } else if (!inInfield[gx][gz] && dist <= 6.2 && Math.abs(nearest.curvature) > 0.065) {
                    // Wide Formula 1 gravel runoff traps with recessed anti-mob lights!
                    floor = (Math.floorMod(lx, 6) == 0 && Math.floorMod(lz, 6) == 0)
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                } else if (lz >= -25 && lz <= -17 && lx >= -12 && lx <= 12) {
                    // Grand Pit Lane & Showroom Complex pad (well-lit!)
                    floor = (Math.floorMod(lx, 5) == 0 && (lz == -24 || lz == -18))
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : pitFloor;
                } else if (lz >= -11 && lz <= -2 && lx >= -16 && lx <= -4) {
                    // Packed Ice Drift Practice Donut Pad with recessed glow!
                    floor = (Math.floorMod(lx, 5) == 0 && Math.floorMod(lz, 5) == 0)
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : Blocks.PACKED_ICE.defaultBlockState();
                } else if (lz >= 4 && lz <= 18 && lx >= -16 && lx <= 14) {
                    // Mega Infield Stunt Jump Park runway (lit flush)
                    floor = (Math.floorMod(lx, 6) == 0 && (lz == 5 || lz == 11 || lz == 17))
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : stuntFloor;
                } else {
                    // Striped stadium turf with recessed 6x6 anti-mob floodlight grid (prevents ALL mob spawns!)
                    if (Math.floorMod(lx, 6) == 0 && Math.floorMod(lz, 6) == 0) {
                        floor = Blocks.SEA_LANTERN.defaultBlockState();
                    } else {
                        floor = ((lx / 2 + lz / 2) & 1) == 0 ? turf : turfLight;
                    }
                }

                trackAndTurf.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, lx, 0, lz, facing), floor, false));
            }
        }

        // Phase 4A: 35-Block South Hot Wheels Orange Track Express Lane + 5 Turbo Boosters (y = 1, z = 38)
        Direction backFlow = GrandPrixArenaLayout.rotateDir(Direction.WEST, facing);
        BlockState orangeBack = ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState()
                .setValue(HotWheelsTrackBlock.FACING, backFlow)
                .setValue(HotWheelsTrackBlock.SHAPE, RoadShape.STRAIGHT);
        BlockState boosterBack = ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState()
                .setValue(TrackBoostPadBlock.FACING, backFlow);

        for (int lx = -22; lx <= 12; lx++) {
            boolean isBooster = (lx == 10 || lx == 2 || lx == -6 || lx == -14 || lx == -20);
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 1, 38, facing),
                    isBooster ? boosterBack : orangeBack, false));
        }

        // North Main Straight Turbo Boosters (heading EAST clockwise)
        Direction frontFlow = GrandPrixArenaLayout.rotateDir(Direction.EAST, facing);
        for (int bx : new int[]{-16, 6, 16}) {
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, bx, 1, -36, facing),
                    ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, frontFlow),
                    false));
        }

        // Phase 4B: Mega Infield Twin Long Stunt Jump Lanes (z = 8 & z = 14)
        Direction stuntEast = GrandPrixArenaLayout.rotateDir(Direction.EAST, facing);
        Direction stuntWest = GrandPrixArenaLayout.rotateDir(Direction.WEST, facing);
        // Lane 1 (Eastbound mega jump at z = 8)
        for (int lx = -14; lx <= -7; lx++) {
            BlockState piece = (lx == -14 || lx == -10)
                    ? ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, stuntEast)
                    : ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntEast);
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 1, 8, facing), piece, false));
        }
        propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, -6, 1, 8, facing),
                ModBlocks.TRACK_RAMP.get().defaultBlockState().setValue(TrackRampBlock.FACING, stuntEast), false));
        // Landing strip after 8-block gap (x = 3..12)
        for (int lx = 3; lx <= 12; lx++) {
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 1, 8, facing),
                    ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntEast), false));
        }

        // Lane 2 (Westbound mega jump at z = 14)
        for (int lx = 5; lx <= 12; lx++) {
            BlockState piece = (lx == 12 || lx == 8)
                    ? ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, stuntWest)
                    : ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntWest);
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 1, 14, facing), piece, false));
        }
        propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, 4, 1, 14, facing),
                ModBlocks.TRACK_RAMP.get().defaultBlockState().setValue(TrackRampBlock.FACING, stuntWest), false));
        for (int lx = -14; lx <= -5; lx++) {
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 1, 14, facing),
                    ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntWest), false));
        }

        // Phase 4C: Continuous Trackside F1 Guardrail Borders on BOTH sides of the road (prevents going off track!)
        // + Organic Curved Outer Stadium Barriers & Safety Catch-Fencing!
        List<int[]> perimeterPositions = new ArrayList<>();
        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                int gx = lx + HALF_X;
                int gz = lz + HALF_Z;
                if (!inStadium[gx][gz]) {
                    continue;
                }

                boolean isPerimeter = isPerimeterCell(inStadium, gx, gz, width, depth);
                if (isPerimeter) {
                    BlockState barrier;
                    if (Math.floorMod(lx + lz, 8) == 0) {
                        barrier = Blocks.SEA_LANTERN.defaultBlockState();
                    } else {
                        barrier = ((Math.abs(lx + lz)) % 3 == 0)
                                ? Blocks.ORANGE_CONCRETE.defaultBlockState()
                                : Blocks.WHITE_CONCRETE.defaultBlockState();
                    }
                    propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, 1, lz, facing), barrier, false));
                    propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                            GrandPrixArenaLayout.toWorld(centerGround, lx, 2, lz, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                    perimeterPositions.add(new int[]{lx, lz});
                    continue;
                }

                // 1-block-tall trackside guardrail hugging BOTH inner and outer edges of the entire 7-lane curved road!
                double dist = distGrid[gx][gz];
                if (dist > 4.45 && dist <= 5.45) {
                    // Leave a clean 4-block Pit Lane access opening in front of the Grand Pit Pavilion & keep Race Podium clear
                    boolean isPitOpening = (inInfield[gx][gz] && lx >= -2 && lx <= 1 && lz >= -32 && lz <= -28);
                    boolean isPodiumSpot = (lx == 2 && lz == -30);
                    boolean isStartArchPillar = (lx == 0 && (lz == -40 || lz == -32));
                    if (!isPitOpening && !isPodiumSpot && !isStartArchPillar) {
                        BlockState guardrail;
                        if (Math.floorMod(lx + lz, 8) == 0) {
                            guardrail = Blocks.SEA_LANTERN.defaultBlockState();
                        } else {
                            guardrail = ((lx + lz) & 1) == 0
                                    ? Blocks.RED_CONCRETE.defaultBlockState()
                                    : Blocks.WHITE_CONCRETE.defaultBlockState();
                        }
                        propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                                GrandPrixArenaLayout.toWorld(centerGround, lx, 1, lz, facing), guardrail, false));
                    }
                }
            }
        }

        // Twin Main Grandstand Bleachers overlooking the North Start/Finish Straight (+ night lanterns!)
        for (int lx = -20; lx <= 18; lx++) {
            if (Math.abs(lx) <= 1) {
                continue; // Center VIP walkway gap
            }
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 1, -41, facing),
                    Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, GrandPrixArenaLayout.rotateDir(Direction.NORTH, facing)), false));
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 2, -42, facing),
                    Blocks.SMOOTH_RED_SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, GrandPrixArenaLayout.rotateDir(Direction.NORTH, facing)), false));
            propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, lx, 3, -43, facing),
                    Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, GrandPrixArenaLayout.rotateDir(Direction.NORTH, facing)), false));
            if (Math.floorMod(lx, 6) == 0) {
                propsAndWalls.add(new GrandPrixArenaLayout.Placement(
                        GrandPrixArenaLayout.toWorld(centerGround, lx, 4, -43, facing), Blocks.LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5A: Towering Checkered Start/Finish Gantry Archway spanning the 7-lane Main Straight (x = 0, z = -40..-32)!
        for (int y = 1; y <= 6; y++) {
            BlockState pillar = (y % 2 == 1) ? Blocks.BLACK_CONCRETE.defaultBlockState() : Blocks.ORANGE_CONCRETE.defaultBlockState();
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, 0, y, -40, facing), pillar, false));
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, 0, y, -32, facing), pillar, false));
        }
        for (int lz = -40; lz <= -32; lz++) {
            BlockState banner = (Math.abs(lz) % 2 == 0) ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, 0, 6, lz, facing), banner, false));
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, 0, 7, lz, facing), Blocks.ORANGE_CONCRETE.defaultBlockState(), false));
            if (lz >= -39 && lz <= -33) {
                landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, 0, 5, lz, facing), Blocks.SEA_LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5B: 22 Tall Stadium Floodlight Towers spaced evenly around the 101x101 curved perimeter!
        if (!perimeterPositions.isEmpty()) {
            int towerCount = 22;
            int step = Math.max(1, perimeterPositions.size() / towerCount);
            for (int t = 0; t < towerCount; t++) {
                int[] pos = perimeterPositions.get((t * step) % perimeterPositions.size());
                int tx = pos[0];
                int tz = pos[1];
                landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, tx, 1, tz, facing), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), false));
                for (int y = 2; y <= 7; y++) {
                    landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, tx, y, tz, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                }
                landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, tx, 8, tz, facing), Blocks.SEA_LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5C: Grand Pit Lane & Hot Wheels Showroom Pavilion (2x RC Stalls + 6x Glass Display Cases!)
        Direction pitFront = GrandPrixArenaLayout.rotateDir(Direction.NORTH, facing);
        landmarks.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, -2, 1, -21, facing),
                ModBlocks.RC_STALL.get().defaultBlockState().setValue(RcStallBlock.FACING, pitFront), false));
        landmarks.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, 2, 1, -21, facing),
                ModBlocks.RC_STALL.get().defaultBlockState().setValue(RcStallBlock.FACING, pitFront), false));
        // Built-in Race Control Podium right beside the Start/Finish straight!
        landmarks.add(new GrandPrixArenaLayout.Placement(
                GrandPrixArenaLayout.toWorld(centerGround, 2, 1, -30, facing),
                ModBlocks.RACE_PODIUM.get().defaultBlockState().setValue(RacePodiumBlock.FACING, pitFront), false));

        for (int gxPos : new int[]{-8, -6, -4, 4, 6, 8}) {
            landmarks.add(new GrandPrixArenaLayout.Placement(
                    GrandPrixArenaLayout.toWorld(centerGround, gxPos, 1, -21, facing),
                    ModBlocks.RC_GLASS_CASE.get().defaultBlockState().setValue(RcGlassCaseBlock.FACING, pitFront), false));
        }

        for (int y = 1; y <= 4; y++) {
            for (int px : new int[]{-10, 0, 10}) {
                landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, px, y, -23, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
                landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, px, y, -19, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            }
        }
        for (int lx = -10; lx <= 10; lx++) {
            for (int lz = -23; lz <= -19; lz++) {
                BlockState roof = (Math.abs(lx) % 2 == 0) ? Blocks.ORANGE_WOOL.defaultBlockState() : Blocks.WHITE_WOOL.defaultBlockState();
                landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, lx, 5, lz, facing), roof, false));
            }
        }
        for (int lx : new int[]{-6, 0, 6}) {
            landmarks.add(new GrandPrixArenaLayout.Placement(GrandPrixArenaLayout.toWorld(centerGround, lx, 4, -21, facing), Blocks.LANTERN.defaultBlockState(), false));
        }

        List<GrandPrixArenaLayout.Placement> all = new ArrayList<>(
                clearing.size() + foundation.size() + trackAndTurf.size() + propsAndWalls.size() + landmarks.size());
        all.addAll(clearing);
        all.addAll(foundation);
        all.addAll(trackAndTurf);
        all.addAll(propsAndWalls);
        all.addAll(landmarks);
        return all;
    }

    private static BlockState pickRoadStateForSpline(SplinePoint sp, Direction arenaFacing) {
        double absTx = Math.abs(sp.tx);
        double absTz = Math.abs(sp.tz);

        if (absTx > absTz * 1.9) {
            Direction local = sp.tx >= 0 ? Direction.EAST : Direction.WEST;
            return ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                    .setValue(AsphaltRoadBlock.FACING, GrandPrixArenaLayout.rotateDir(local, arenaFacing))
                    .setValue(AsphaltRoadBlock.SHAPE, RoadShape.STRAIGHT);
        }
        if (absTz > absTx * 1.9) {
            Direction local = sp.tz >= 0 ? Direction.SOUTH : Direction.NORTH;
            return ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                    .setValue(AsphaltRoadBlock.FACING, GrandPrixArenaLayout.rotateDir(local, arenaFacing))
                    .setValue(AsphaltRoadBlock.SHAPE, RoadShape.STRAIGHT);
        }

        Direction approxFacing = (absTx >= absTz)
                ? (sp.tx >= 0 ? Direction.EAST : Direction.WEST)
                : (sp.tz >= 0 ? Direction.SOUTH : Direction.NORTH);
        RoadShape curve = sp.curvature >= 0 ? RoadShape.CURVE_RIGHT : RoadShape.CURVE_LEFT;
        return ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                .setValue(AsphaltRoadBlock.FACING, GrandPrixArenaLayout.rotateDir(approxFacing, arenaFacing))
                .setValue(AsphaltRoadBlock.SHAPE, curve);
    }

    private static boolean isPerimeterCell(boolean[][] grid, int gx, int gz, int w, int d) {
        if (!grid[gx][gz]) {
            return false;
        }
        if (gx == 0 || gz == 0 || gx == w - 1 || gz == d - 1) {
            return true;
        }
        return !grid[gx - 1][gz] || !grid[gx + 1][gz] || !grid[gx][gz - 1] || !grid[gx][gz + 1];
    }

    private static List<SplinePoint> sampleClosedSpline() {
        int n = WAYPOINTS.length;
        int perSeg = SAMPLES / n;
        List<double[]> raw = new ArrayList<>(n * perSeg);

        for (int i = 0; i < n; i++) {
            double[] p0 = WAYPOINTS[(i - 1 + n) % n];
            double[] p1 = WAYPOINTS[i];
            double[] p2 = WAYPOINTS[(i + 1) % n];
            double[] p3 = WAYPOINTS[(i + 2) % n];

            for (int s = 0; s < perSeg; s++) {
                double t = s / (double) perSeg;
                double t2 = t * t;
                double t3 = t2 * t;

                double x = 0.5 * ((2.0 * p1[0])
                        + (-p0[0] + p2[0]) * t
                        + (2.0 * p0[0] - 5.0 * p1[0] + 4.0 * p2[0] - p3[0]) * t2
                        + (-p0[0] + 3.0 * p1[0] - 3.0 * p2[0] + p3[0]) * t3);
                double z = 0.5 * ((2.0 * p1[1])
                        + (-p0[1] + p2[1]) * t
                        + (2.0 * p0[1] - 5.0 * p1[1] + 4.0 * p2[1] - p3[1]) * t2
                        + (-p0[1] + 3.0 * p1[1] - 3.0 * p2[1] + p3[1]) * t3);
                raw.add(new double[]{x, z});
            }
        }

        int m = raw.size();
        List<SplinePoint> points = new ArrayList<>(m);
        for (int i = 0; i < m; i++) {
            double[] prev = raw.get((i - 2 + m) % m);
            double[] curr = raw.get(i);
            double[] next = raw.get((i + 2) % m);

            double tx = next[0] - prev[0];
            double tz = next[1] - prev[1];
            double len = Math.hypot(tx, tz);
            if (len > 1e-6) {
                tx /= len;
                tz /= len;
            }

            double v1x = curr[0] - prev[0];
            double v1z = curr[1] - prev[1];
            double v2x = next[0] - curr[0];
            double v2z = next[1] - curr[1];
            double cross = v1x * v2z - v1z * v2x;
            double denom = Math.max(1e-4, Math.hypot(v1x, v1z) * Math.hypot(v2x, v2z));
            double curvature = cross / denom;

            points.add(new SplinePoint(curr[0], curr[1], tx, tz, curvature));
        }
        return points;
    }

    private static boolean isPointInsidePolygon(double px, double pz, List<SplinePoint> poly) {
        boolean inside = false;
        int n = poly.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double xi = poly.get(i).x;
            double zi = poly.get(i).z;
            double xj = poly.get(j).x;
            double zj = poly.get(j).z;

            boolean intersect = ((zi > pz) != (zj > pz))
                    && (px < (xj - xi) * (pz - zi) / ((zj - zi) + 1e-9) + xi);
            if (intersect) {
                inside = !inside;
            }
        }
        return inside;
    }
}
