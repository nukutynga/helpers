package com.example.orescanner;

/** tier = the cheapest scanner that sees this ore. */
public enum Ore {
    COAL(1, 0xFF777777), COPPER(1, 0xFFE0834A), IRON(1, 0xFFE8C0A0),
    GOLD(2, 0xFFFFD83D), REDSTONE(2, 0xFFFF3B30), LAPIS(2, 0xFF3D6BFF),
    DIAMOND(3, 0xFF4DF3E8), EMERALD(3, 0xFF33E066), DEBRIS(3, 0xFFC45AE0);

    public final int tier;
    public final int color;

    Ore(int tier, int color) {
        this.tier = tier;
        this.color = color;
    }

    static Ore of(String blockName) {
        if (blockName.equals("ancient_debris")) return DEBRIS;
        if (!blockName.endsWith("_ore")) return null;
        for (Ore ore : values()) {
            if (blockName.contains(ore.name().toLowerCase(java.util.Locale.ROOT))) return ore;
        }
        return null;
    }
}
