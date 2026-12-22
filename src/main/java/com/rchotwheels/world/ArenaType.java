package com.rchotwheels.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.List;
import java.util.Locale;

public enum ArenaType {
    GRAND_PRIX("grand_prix", 55, 47, 140, 34, -2, -8, -1, -15),
    MEGA_CIRCUIT("mega_circuit", 101, 101, 320, 90, 0, -22, 0, -36);

    private final String id;
    private final int width;
    private final int depth;
    private final int clearPerTick;
    private final int buildPerTick;
    private final int pitLocalX;
    private final int pitLocalZ;
    private final int archLocalX;
    private final int archLocalZ;

    ArenaType(String id, int width, int depth, int clearPerTick, int buildPerTick,
              int pitLocalX, int pitLocalZ, int archLocalX, int archLocalZ) {
        this.id = id;
        this.width = width;
        this.depth = depth;
        this.clearPerTick = clearPerTick;
        this.buildPerTick = buildPerTick;
        this.pitLocalX = pitLocalX;
        this.pitLocalZ = pitLocalZ;
        this.archLocalX = archLocalX;
        this.archLocalZ = archLocalZ;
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
