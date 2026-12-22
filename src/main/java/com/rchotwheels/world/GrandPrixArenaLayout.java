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
 * Generates an organic, non-rectangular 55x47 Formula 1 / Hot Wheels Grand Prix Mega Circuit
 * driven by a smooth closed Catmull-Rom spline:
 * - Wide 5-block curved Racing Asphalt circuit with Start/Finish straight, wide sweeping Turn 1 hairpin,
 *   an inward East S-Curve Chicane, South Hot Wheels Orange Track Turbo Express straight, and a sweeping West Carousel bowl!
 * - Curved outer stadium barriers (wrapping the organic spline silhouette — NOT a box/rectangle!),
 *   F1 red-and-white apex curbs, gravel runoff traps, Start/Finish gantry arch, grandstands,
 *   8 corner/perimeter floodlight towers, infield Stunt Jump Park, and a Pit Lane showroom pavilion!
 */
public final class GrandPrixArenaLayout {
    public static final int HALF_X = 27; // 55 blocks wide (-27..+27)
    public static final int HALF_Z = 23; // 47 blocks deep (-23..+23)

    private static final double[][] WAYPOINTS = {
            {-13.0, -15.0}, // Front Straight start
            { -1.0, -15.0}, // Start/Finish Line & Gantry Arch
            { 11.0, -15.0}, // Turn 1 braking zone
            { 20.0, -10.0}, // Turn 1 wide sweeping hairpin
            { 21.0,  -2.0}, // Turn 1 exit
            { 13.0,   2.0}, // Turn 2 inward East S-Chicane apex
            { 12.0,   8.0}, // Turn 3 S-Chicane exit
            { 18.0,  14.5}, // Turn 4 South-East sweeping bowl
            {  6.0,  17.0}, // South Turbo Express Straight start
            {-10.0,  17.0}, // South Turbo Express Straight end
            {-20.5,  10.0}, // Turn 5 West Carousel Bowl
            {-21.5,  -4.0}  // Turn 6 Fast North-West Sweeper
    };

    private static final int SAMPLES = 480;

    private static volatile boolean[][] cachedFootprintMask;

    public record Placement(BlockPos worldPos, BlockState state, boolean isClearing) {}

    private record SplinePoint(double x, double z, double tx, double tz, double curvature) {}

    private GrandPrixArenaLayout() {}

    /**
     * Returns the exact organic curved stadium footprint mask [lx + HALF_X][lz + HALF_Z].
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
                computed[lx + HALF_X][lz + HALF_Z] = insideLoop || Math.sqrt(minDistSqr) <= 5.8;
            }
        }
        cachedFootprintMask = computed;
        return computed;
    }

    public static List<Placement> generate(BlockPos centerGround, Direction facing) {
        List<SplinePoint> spline = sampleClosedSpline();

        int width = HALF_X * 2 + 1;
        int depth = HALF_Z * 2 + 1;
        boolean[][] inStadium = new boolean[width][depth];
        double[][] distGrid = new double[width][depth];
        int[][] nearestIdx = new int[width][depth];
        boolean[][] inInfield = new boolean[width][depth];

        // Classify every (lx, lz) in the 55x47 bounding region using exact spline distance & polygon interior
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
                // Organic curved stadium envelope: infield + generous runoff band hugging the curved track!
                inStadium[gx][gz] = insideLoop || dist <= 5.8;
            }
        }

        List<Placement> clearing = new ArrayList<>();
        List<Placement> foundation = new ArrayList<>();
        List<Placement> trackAndTurf = new ArrayList<>();
        List<Placement> propsAndWalls = new ArrayList<>();
        List<Placement> landmarks = new ArrayList<>();

        // Phase 1: Clear airspace ONLY inside the organic curved stadium footprint (y = 0..7)
        for (int y = 7; y >= 0; y--) {
            for (int lx = -HALF_X; lx <= HALF_X; lx++) {
                for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                    if (!inStadium[lx + HALF_X][lz + HALF_Z]) {
                        continue;
                    }
                    if (lx == 0 && lz == 0 && y == 1) {
                        continue; // Keep construction stake intact until finished
                    }
                    clearing.add(new Placement(toWorld(centerGround, lx, y, lz, facing), Blocks.AIR.defaultBlockState(), true));
                }
            }
        }

        // Phase 2: Solid flat foundation pad matching the organic curved stadium shape (y = -1)
        for (int lx = -HALF_X; lx <= HALF_X; lx++) {
            for (int lz = -HALF_Z; lz <= HALF_Z; lz++) {
                if (!inStadium[lx + HALF_X][lz + HALF_Z]) {
                    continue;
                }
                foundation.add(new Placement(toWorld(centerGround, lx, -1, lz, facing), Blocks.STONE_BRICKS.defaultBlockState(), false));
            }
        }

        // Phase 3: Curved Asphalt Circuit, F1 Curbs, Gravel Runoff Traps, Pit Pad & Striped Turf (y = 0)
        BlockState wideRoad = ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                .setValue(AsphaltRoadBlock.FACING, rotateDir(Direction.NORTH, facing))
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
                } else if (dist <= 2.45) {
                    // Wide 5-block curved Racing Asphalt circuit!
                    if (lz >= -18 && lz <= -12 && lx == -1) {
                        // Checkered Start/Finish Line across the entire Front Straight!
                        floor = ((lx + lz) & 1) == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
                    } else if (dist <= 0.68) {
                        // Center racing line with oriented straight / curved dashed road markings!
                        floor = pickRoadStateForSpline(nearest, facing);
                    } else {
                        // Seamless wide racing tarmac (keeps +12% speed & +20% drift bonus across the full width!)
                        floor = wideRoad;
                    }
                } else if (dist <= 3.35) {
                    // Iconic curved Formula 1 red-and-white rumble-strip apex curbs with recessed night LED lights!
                    if (Math.floorMod(lx + lz, 6) == 0 && Math.floorMod(lx, 2) == 0) {
                        floor = Blocks.SEA_LANTERN.defaultBlockState();
                    } else {
                        floor = ((lx + lz) & 1) == 0 ? Blocks.RED_CONCRETE.defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
                    }
                } else if (!inInfield[gx][gz] && dist <= 4.75 && Math.abs(nearest.curvature) > 0.085) {
                    // Authentic F1 sand/gravel runoff traps with anti-mob recessed lighting!
                    floor = (Math.floorMod(lx, 6) == 0 && Math.floorMod(lz, 6) == 0)
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                } else if (lz >= -9 && lz <= -5 && lx >= -7 && lx <= 3) {
                    // North Infield Pit Lane & Showroom Pavilion pad (lit flush)
                    floor = (Math.floorMod(lx, 4) == 0 && lz == -7)
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : pitFloor;
                } else if (lz >= 2 && lz <= 6 && lx >= -10 && lx <= 2) {
                    // Central Stunt Jump Runway pad (lit flush)
                    floor = (Math.floorMod(lx, 5) == 0 && (lz == 2 || lz == 6))
                            ? Blocks.SEA_LANTERN.defaultBlockState()
                            : stuntFloor;
                } else {
                    // Striped stadium grass infield with flush anti-mob stadium uplight grid (light >= 6 everywhere!)
                    if (Math.floorMod(lx, 6) == 0 && Math.floorMod(lz, 6) == 0) {
                        floor = Blocks.SEA_LANTERN.defaultBlockState();
                    } else {
                        floor = ((lx + lz) / 2 & 1) == 0 ? turf : turfLight;
                    }
                }

                trackAndTurf.add(new Placement(toWorld(centerGround, lx, 0, lz, facing), floor, false));
            }
        }

        // Phase 4A: South Back Straight Hot Wheels Orange Track Express Lane + 3 Turbo Boosters (y = 1, z = 17)
        Direction backFlow = rotateDir(Direction.WEST, facing);
        BlockState orangeBack = ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState()
                .setValue(HotWheelsTrackBlock.FACING, backFlow)
                .setValue(HotWheelsTrackBlock.SHAPE, RoadShape.STRAIGHT);
        BlockState boosterBack = ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState()
                .setValue(TrackBoostPadBlock.FACING, backFlow);

        for (int lx = -9; lx <= 6; lx++) {
            BlockState piece = (lx == 4 || lx == -2 || lx == -8) ? boosterBack : orangeBack;
            propsAndWalls.add(new Placement(toWorld(centerGround, lx, 1, 17, facing), piece, false));
        }

        // Front Straight Turbo Boosters right past the Start/Finish Line (heading EAST clockwise)
        Direction frontFlow = rotateDir(Direction.EAST, facing);
        propsAndWalls.add(new Placement(
                toWorld(centerGround, 4, 1, -15, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, frontFlow),
                false
        ));
        propsAndWalls.add(new Placement(
                toWorld(centerGround, -9, 1, -15, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, frontFlow),
                false
        ));

        // Phase 4B: Central Infield Twin Stunt Jump Park (y = 1, z = 4)
        Direction stuntEast = rotateDir(Direction.EAST, facing);
        Direction stuntWest = rotateDir(Direction.WEST, facing);
        propsAndWalls.add(new Placement(toWorld(centerGround, -9, 1, 4, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, stuntEast), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, -8, 1, 4, facing),
                ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntEast), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, -7, 1, 4, facing),
                ModBlocks.TRACK_RAMP.get().defaultBlockState().setValue(TrackRampBlock.FACING, stuntEast), false));

        propsAndWalls.add(new Placement(toWorld(centerGround, -1, 1, 4, facing),
                ModBlocks.TRACK_RAMP.get().defaultBlockState().setValue(TrackRampBlock.FACING, stuntWest), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, 0, 1, 4, facing),
                ModBlocks.HOTWHEELS_TRACK.get().defaultBlockState().setValue(HotWheelsTrackBlock.FACING, stuntWest), false));
        propsAndWalls.add(new Placement(toWorld(centerGround, 1, 1, 4, facing),
                ModBlocks.TRACK_BOOST_PAD.get().defaultBlockState().setValue(TrackBoostPadBlock.FACING, stuntWest), false));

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
                    propsAndWalls.add(new Placement(toWorld(centerGround, lx, 1, lz, facing), barrier, false));
                    propsAndWalls.add(new Placement(toWorld(centerGround, lx, 2, lz, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                    perimeterPositions.add(new int[]{lx, lz});
                    continue;
                }

                // 1-block-tall trackside guardrail hugging BOTH inner and outer edges of the entire curved road!
                double dist = distGrid[gx][gz];
                if (dist > 3.35 && dist <= 4.35) {
                    // Leave a clean 3-block Pit Lane access opening in front of the North Pit Pavilion & keep Race Podium clear
                    boolean isPitOpening = (inInfield[gx][gz] && lx >= -3 && lx <= -1 && lz >= -13 && lz <= -9);
                    boolean isPodiumSpot = (lx == 1 && lz == -11);
                    boolean isStartArchPillar = (lx == -1 && (lz == -18 || lz == -12));
                    if (!isPitOpening && !isPodiumSpot && !isStartArchPillar) {
                        BlockState guardrail;
                        if (Math.floorMod(lx + lz, 8) == 0) {
                            guardrail = Blocks.SEA_LANTERN.defaultBlockState();
                        } else {
                            guardrail = ((lx + lz) & 1) == 0
                                    ? Blocks.RED_CONCRETE.defaultBlockState()
                                    : Blocks.WHITE_CONCRETE.defaultBlockState();
                        }
                        propsAndWalls.add(new Placement(toWorld(centerGround, lx, 1, lz, facing), guardrail, false));
                    }
                }
            }
        }

        // Front Straight Main Grandstand Bleachers overlooking the Start/Finish Line (+ night lights!)
        for (int lx = -9; lx <= 7; lx++) {
            propsAndWalls.add(new Placement(toWorld(centerGround, lx, 1, -20, facing),
                    Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, rotateDir(Direction.NORTH, facing)), false));
            propsAndWalls.add(new Placement(toWorld(centerGround, lx, 2, -21, facing),
                    Blocks.SMOOTH_RED_SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, rotateDir(Direction.NORTH, facing)), false));
            if (Math.floorMod(lx, 5) == 0) {
                propsAndWalls.add(new Placement(toWorld(centerGround, lx, 3, -21, facing), Blocks.LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5A: Towering Checkered Start/Finish Gantry Archway spanning the 5-lane Front Straight (x = -1, z = -18..-12)!
        for (int y = 1; y <= 5; y++) {
            BlockState pillar = (y % 2 == 1) ? Blocks.BLACK_CONCRETE.defaultBlockState() : Blocks.ORANGE_CONCRETE.defaultBlockState();
            landmarks.add(new Placement(toWorld(centerGround, -1, y, -18, facing), pillar, false));
            landmarks.add(new Placement(toWorld(centerGround, -1, y, -12, facing), pillar, false));
        }
        for (int lz = -18; lz <= -12; lz++) {
            BlockState banner = (Math.abs(lz) % 2 == 0) ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.BLACK_CONCRETE.defaultBlockState();
            landmarks.add(new Placement(toWorld(centerGround, -1, 5, lz, facing), banner, false));
            landmarks.add(new Placement(toWorld(centerGround, -1, 6, lz, facing), Blocks.ORANGE_CONCRETE.defaultBlockState(), false));
            if (lz >= -17 && lz <= -13) {
                landmarks.add(new Placement(toWorld(centerGround, -1, 4, lz, facing), Blocks.SEA_LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5B: 12 Stadium Floodlight Towers spaced evenly around the curved perimeter!
        if (!perimeterPositions.isEmpty()) {
            int towerCount = 12;
            int step = Math.max(1, perimeterPositions.size() / towerCount);
            for (int t = 0; t < towerCount; t++) {
                int[] pos = perimeterPositions.get((t * step) % perimeterPositions.size());
                int tx = pos[0];
                int tz = pos[1];
                landmarks.add(new Placement(toWorld(centerGround, tx, 1, tz, facing), Blocks.POLISHED_BLACKSTONE.defaultBlockState(), false));
                for (int y = 2; y <= 6; y++) {
                    landmarks.add(new Placement(toWorld(centerGround, tx, y, tz, facing), Blocks.IRON_BARS.defaultBlockState(), false));
                }
                landmarks.add(new Placement(toWorld(centerGround, tx, 7, tz, facing), Blocks.SEA_LANTERN.defaultBlockState(), false));
            }
        }

        // Phase 5C: North Infield Pit Lane Hobby Pavilion (RC Stall + 2 Glass Display Cases under striped canopy!)
        Direction pitFront = rotateDir(Direction.NORTH, facing);
        landmarks.add(new Placement(
                toWorld(centerGround, -2, 1, -7, facing),
                ModBlocks.RC_STALL.get().defaultBlockState().setValue(RcStallBlock.FACING, pitFront),
                false
        ));
        landmarks.add(new Placement(
                toWorld(centerGround, -4, 1, -7, facing),
                ModBlocks.RC_GLASS_CASE.get().defaultBlockState().setValue(RcGlassCaseBlock.FACING, pitFront),
                false
        ));
        landmarks.add(new Placement(
                toWorld(centerGround, 0, 1, -7, facing),
                ModBlocks.RC_GLASS_CASE.get().defaultBlockState().setValue(RcGlassCaseBlock.FACING, pitFront),
                false
        ));
        // Built-in Race Control Podium right beside the Start/Finish Pit Lane!
        landmarks.add(new Placement(
                toWorld(centerGround, 1, 1, -11, facing),
                ModBlocks.RACE_PODIUM.get().defaultBlockState().setValue(RacePodiumBlock.FACING, pitFront),
                false
        ));
        for (int y = 1; y <= 3; y++) {
            landmarks.add(new Placement(toWorld(centerGround, -6, y, -8, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, 2, y, -8, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, -6, y, -6, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
            landmarks.add(new Placement(toWorld(centerGround, 2, y, -6, facing), Blocks.OAK_FENCE.defaultBlockState(), false));
        }
        for (int lx = -6; lx <= 2; lx++) {
            for (int lz = -8; lz <= -6; lz++) {
                BlockState roof = (Math.abs(lx) % 2 == 0) ? Blocks.ORANGE_WOOL.defaultBlockState() : Blocks.WHITE_WOOL.defaultBlockState();
                landmarks.add(new Placement(toWorld(centerGround, lx, 4, lz, facing), roof, false));
            }
        }
        landmarks.add(new Placement(toWorld(centerGround, -2, 3, -8, facing), Blocks.LANTERN.defaultBlockState(), false));

        List<Placement> all = new ArrayList<>(clearing.size() + foundation.size() + trackAndTurf.size() + propsAndWalls.size() + landmarks.size());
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

        // Straight segments (horizontal or vertical tangent)
        if (absTx > absTz * 1.9) {
            Direction local = sp.tx >= 0 ? Direction.EAST : Direction.WEST;
            return ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                    .setValue(AsphaltRoadBlock.FACING, rotateDir(local, arenaFacing))
                    .setValue(AsphaltRoadBlock.SHAPE, RoadShape.STRAIGHT);
        }
        if (absTz > absTx * 1.9) {
            Direction local = sp.tz >= 0 ? Direction.SOUTH : Direction.NORTH;
            return ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                    .setValue(AsphaltRoadBlock.FACING, rotateDir(local, arenaFacing))
                    .setValue(AsphaltRoadBlock.SHAPE, RoadShape.STRAIGHT);
        }

        // Curved diagonal spline segments -> pick matching smooth 90-degree curved road block!
        Direction approxFacing;
        if (absTx >= absTz) {
            approxFacing = sp.tx >= 0 ? Direction.EAST : Direction.WEST;
        } else {
            approxFacing = sp.tz >= 0 ? Direction.SOUTH : Direction.NORTH;
        }
        RoadShape curve = sp.curvature >= 0 ? RoadShape.CURVE_RIGHT : RoadShape.CURVE_LEFT;
        return ModBlocks.ASPHALT_ROAD.get().defaultBlockState()
                .setValue(AsphaltRoadBlock.FACING, rotateDir(approxFacing, arenaFacing))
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

            // Signed curvature indicator from adjacent tangents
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
