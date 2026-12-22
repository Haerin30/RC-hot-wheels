package com.rchotwheels.event;

import java.util.Locale;

/**
 * Selectable race modes inside the Race Organizer Setup & Multiplayer Lobby popup.
 */
public enum RaceMode {
    GRAND_PRIX("grand_prix", true, 1, false),
    MULTIPLAYER_VERSUS("multiplayer_pvp", false, 2, false),
    TIME_TRIAL("time_trial", false, 1, true);

    private final String id;
    private final boolean fillsWithAi;
    private final int minPlayers;
    private final boolean soloOnly;

    RaceMode(String id, boolean fillsWithAi, int minPlayers, boolean soloOnly) {
        this.id = id;
        this.fillsWithAi = fillsWithAi;
        this.minPlayers = minPlayers;
        this.soloOnly = soloOnly;
    }

    public String getId() {
        return id;
    }

    public boolean fillsWithAi() {
        return fillsWithAi;
    }

    public int getMinPlayers() {
        return minPlayers;
    }

    public boolean isSoloOnly() {
        return soloOnly;
    }

    public RaceMode next() {
        RaceMode[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }

    public RaceMode prev() {
        RaceMode[] vals = values();
        return vals[(this.ordinal() - 1 + vals.length) % vals.length];
    }

    public static RaceMode byId(String id) {
        if (id == null || id.isEmpty()) {
            return GRAND_PRIX;
        }
        String norm = id.toLowerCase(Locale.ROOT);
        for (RaceMode mode : values()) {
            if (mode.id.equals(norm)) {
                return mode;
            }
        }
        return GRAND_PRIX;
    }
}
