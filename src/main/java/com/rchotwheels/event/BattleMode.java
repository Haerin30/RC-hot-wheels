package com.rchotwheels.event;

import java.util.Locale;

/**
 * Selectable combat modes in the RC Military Battle Organizer Setup & Multiplayer Lobby!
 */
public enum BattleMode {
    SKIRMISH_AI("skirmish_ai", true, 1, false),
    MULTIPLAYER_PVP("multiplayer_pvp", false, 2, false),
    SOLO_SURVIVAL("solo_survival", true, 1, true);

    private final String id;
    private final boolean fillsWithAi;
    private final int minPlayers;
    private final boolean soloOnly;

    BattleMode(String id, boolean fillsWithAi, int minPlayers, boolean soloOnly) {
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

    public BattleMode next() {
        BattleMode[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }

    public BattleMode prev() {
        BattleMode[] vals = values();
        return vals[(this.ordinal() - 1 + vals.length) % vals.length];
    }

    public static BattleMode byId(String id) {
        if (id == null || id.isEmpty()) return SKIRMISH_AI;
        String norm = id.toLowerCase(Locale.ROOT);
        for (BattleMode m : values()) {
            if (m.id.equals(norm)) return m;
        }
        return SKIRMISH_AI;
    }
}
