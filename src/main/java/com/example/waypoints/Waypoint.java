package com.example.waypoints;

record Waypoint(String name, int color, String dimension, int x, int y, int z, boolean visible) {
    static final int[] COLORS = {0xFFFF5555, 0xFF55FF55, 0xFF5599FF, 0xFFFFDD33, 0xFFDD66FF, 0xFFFFFFFF};
    static final String[] COLOR_NAMES = {"красный", "зелёный", "синий", "жёлтый", "фиолетовый", "белый"};

    static final String DEATH = "☠ Смерть";

    boolean isDeath() {
        return name.equals(DEATH);
    }

    String save() {
        return String.join("\t", name.replace('\t', ' '), "" + color, dimension, "" + x, "" + y, "" + z, "" + visible);
    }

    static Waypoint load(String line) {
        String[] p = line.split("\t");
        return new Waypoint(p[0], Math.floorMod(Integer.parseInt(p[1]), COLORS.length), p[2],
                Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]), Boolean.parseBoolean(p[6]));
    }
}
