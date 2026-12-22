package com.rchotwheels.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public enum ArenaType {
    GRAND_PRIX("grand_prix", 55, 47, 140, 34, -2, -8, -1, -15, 1, -11),
    MEGA_CIRCUIT("mega_circuit", 101, 101, 320, 90, 0, -22, 0, -36, 2, -30),
    BATTLE_ARENA("battle_arena", 57, 57, 160, 42, -3, -23, 0, 0, 3, -24);

    private final String id;
    private final int width;
    private final int depth;
    private final int clearPerTick;
    private final int buildPerTick;
    private final int pitLocalX;
    private final int pitLocalZ;
    private final int archLocalX;
    private final int archLocalZ;
    private final int podiumLocalX;
    private final int podiumLocalZ;

    ArenaType(String id, int width, int depth, int clearPerTick, int buildPerTick,
              int pitLocalX, int pitLocalZ, int archLocalX, int archLocalZ,
              int podiumLocalX, int podiumLocalZ) {
        this.id = id;
        this.width = width;
        this.depth = depth;
        this.clearPerTick = clearPerTick;
        this.buildPerTick = buildPerTick;
        this.pitLocalX = pitLocalX;
        this.pitLocalZ = pitLocalZ;
        this.archLocalX = archLocalX;
        this.archLocalZ = archLocalZ;
        this.podiumLocalX = podiumLocalX;
        this.podiumLocalZ = podiumLocalZ;
    }

    public int getPodiumLocalX() {
        return podiumLocalX;
    }

    public int getPodiumLocalZ() {
        return podiumLocalZ;
    }

    /**
     * Ordered racing waypoints around the circuit (starting just after Start/Finish, clockwise!)
     * used by both checkpoint validation and AI rival RC racers!
     */
    public List<Vec3> getRaceWaypoints(BlockPos centerGround, Direction facing) {
        double[][] local = switch (this) {
            case GRAND_PRIX -> new double[][]{
                    { -1.0, -15.0}, // Start/Finish Gate (index 0)
                    { 11.0, -15.0},
                    { 20.0, -10.0},
                    { 21.0,  -2.0},
                    { 13.0,   2.0},
                    { 12.0,   8.0},
                    { 18.0,  14.5},
                    {  6.0,  17.0},
                    {-10.0,  17.0},
                    {-20.5,  10.0},
                    {-21.5,  -4.0},
                    {-13.0, -15.0}
            };
            case MEGA_CIRCUIT -> new double[][]{
                    {  0.0, -36.0}, // Start/Finish Gate (index 0)
                    { 22.0, -36.0},
                    { 39.0, -28.0},
                    { 42.0, -14.0},
                    { 28.0,  -4.0},
                    { 39.0,   9.0},
                    { 26.0,  22.0},
                    { 34.0,  34.0},
                    { 14.0,  38.0},
                    { -6.0,  38.0},
                    {-24.0,  38.0},
                    {-40.0,  30.0},
                    {-43.0,  14.0},
                    {-30.0,   2.0},
                    {-41.0, -14.0},
                    {-37.0, -29.0},
                    {-24.0, -36.0}
            };
            case BATTLE_ARENA -> new double[][]{
                    {-14.0, -14.0}, {14.0, -14.0}, {14.0, 14.0}, {-14.0, 14.0}
            };
        };

        List<Vec3> worldPts = new ArrayList<>(local.length);
        for (double[] p : local) {
            BlockPos bp = GrandPrixArenaLayout.toWorld(centerGround, (int) Math.round(p[0]), 1, (int) Math.round(p[1]), facing);
            worldPts.add(new Vec3(bp.getX() + 0.5, bp.getY() + 0.05, bp.getZ() + 0.5));
        }
        return worldPts;
    }

    /**
     * Returns 4 open infield trackside spots where ambient Villager RC Players stand & drive their RC cars.
     */
    public List<BlockPos> getArenaPlayerSpots(BlockPos centerGround, Direction facing) {
        int[][] local = switch (this) {
            case GRAND_PRIX -> new int[][]{
                    {-9, -10}, // North-West pitside overlook
                    { 6, -10}, // North-East start-straight overlook
                    {-12,  9}, // South-West carousel overlook
                    { 6,  10}  // South-East chicane overlook
            };
            case MEGA_CIRCUIT -> new int[][]{
                    {-14, -28}, // North-West main straight overlook
                    { 14, -28}, // North-East Turn 1 overlook
                    {-18,  24}, // South-West spoon curve overlook
                    { 18,  24}  // South-East parabolica overlook
            };
            case BATTLE_ARENA -> new int[][]{
                    {-21, -21}, // NW Command Post
                    { 21, -21}, // NE Command Post
                    { 21,  21}, // SE Command Post
                    {-21,  21}  // SW Command Post
            };
        };

        List<BlockPos> spots = new ArrayList<>(local.length);
        for (int[] p : local) {
            spots.add(GrandPrixArenaLayout.toWorld(centerGround, p[0], 1, p[1], facing));
        }
        return spots;
    }

    public String getId() {
        return id;
    }

    public int getWidth() {
        return width;
    }

    public int getDepth() {
        return depth;
    }

    public int getHalfX() {
        return width / 2;
    }

    public int getHalfZ() {
        return depth / 2;
    }

    public boolean[][] getFootprintMask() {
        return switch (this) {
            case GRAND_PRIX -> GrandPrixArenaLayout.getFootprintMask();
            case MEGA_CIRCUIT -> MegaCircuitLayout.getFootprintMask();
            case BATTLE_ARENA -> BattleArenaLayout.getFootprintMask();
        };
    }

    public int getClearPerTick() {
        return clearPerTick;
    }

    public int getBuildPerTick() {
        return buildPerTick;
    }

    public int getPitLocalX() {
        return pitLocalX;
    }

    public int getPitLocalZ() {
        return pitLocalZ;
    }

    public int getArchLocalX() {
        return archLocalX;
    }

    public int getArchLocalZ() {
        return archLocalZ;
    }

    public List<GrandPrixArenaLayout.Placement> generate(BlockPos centerGround, Direction facing) {
        return switch (this) {
            case GRAND_PRIX -> GrandPrixArenaLayout.generate(centerGround, facing);
            case MEGA_CIRCUIT -> MegaCircuitLayout.generate(centerGround, facing);
            case BATTLE_ARENA -> BattleArenaLayout.generate(centerGround, facing);
        };
    }

    public static ArenaType byId(String id) {
        if (id == null || id.isEmpty()) {
            return GRAND_PRIX;
        }
        String norm = id.toLowerCase(Locale.ROOT);
        for (ArenaType type : values()) {
            if (type.id.equals(norm)) {
                return type;
            }
        }
        return GRAND_PRIX;
    }
}
