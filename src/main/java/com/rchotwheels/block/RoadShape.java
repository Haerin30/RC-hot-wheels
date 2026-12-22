package com.rchotwheels.block;

import net.minecraft.util.StringRepresentable;

public enum RoadShape implements StringRepresentable {
    STRAIGHT("straight"),
    CURVE_RIGHT("curve_right"),
    CURVE_LEFT("curve_left"),
    WIDE("wide");

    private final String name;

    RoadShape(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public RoadShape nextForRoad() {
        return switch (this) {
            case STRAIGHT -> CURVE_RIGHT;
            case CURVE_RIGHT -> CURVE_LEFT;
            case CURVE_LEFT -> WIDE;
            case WIDE -> STRAIGHT;
        };
    }

    public RoadShape nextForTrack() {
        return switch (this) {
            case STRAIGHT -> CURVE_RIGHT;
            case CURVE_RIGHT -> CURVE_LEFT;
            case CURVE_LEFT, WIDE -> STRAIGHT;
        };
    }
}
