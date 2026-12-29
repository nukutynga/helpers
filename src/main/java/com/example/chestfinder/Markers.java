package com.example.chestfinder;

import com.example.helpers.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/** Projects chest positions onto the HUD, so they are visible through walls. */
final class Markers {
    private static final int COLOR = 0xFF33FF66;
    private static final double NEAR = 0.05;

    static void draw(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.level == null || ChestFinder.found.isEmpty()) return;
        if (!Settings.FINDER.on() || System.currentTimeMillis() > ChestFinder.until) return;
        if (!client.level.dimension().equals(ChestFinder.foundIn)) return;

        float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 forward = player.getViewVector(pt);
        double yaw = Math.toRadians(player.getViewYRot(pt));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        int w = g.guiWidth(), h = g.guiHeight();
        double scale = h / 2.0 / Math.tan(Math.toRadians(com.example.zoom.Zoom.fov()) / 2.0);

        for (ChestFinder.Found f : ChestFinder.found) {
            var a = f.storage().first();
            var b = f.storage().second();
            double x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()) + 1;
            double y0 = a.getY(), y1 = y0 + 1;
            double z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ()) + 1;

            // dot in the middle of the chest (only when it is in front of the player)
            Vec3 m = new Vec3((x0 + x1) / 2, y0 + 0.45, (z0 + z1) / 2).subtract(eye);
            double depth = m.dot(forward);
            if (depth > NEAR && Settings.FINDER_DOT.on()) {
                int px = (int) Math.round(w / 2.0 + m.dot(right) / depth * scale);
                int py = (int) Math.round(h / 2.0 - m.dot(up) / depth * scale);
                circle(g, px, py, 5, 0xC0000000);
                int color = new int[]{COLOR, 0xFFFFDD33, 0xFF33CCFF, 0xFFFFFFFF}[Settings.FINDER_COLOR.index()];
                circle(g, px, py, 3, color);
            }

            Vec3 d = new Vec3((x0 + x1) / 2, y1 + 0.7, (z0 + z1) / 2).subtract(eye);
            double x = d.dot(right), y = d.dot(up), z = d.dot(forward);
            double sx, sy;
            if (z > NEAR) {
                sx = w / 2.0 + x / z * scale;
                sy = h / 2.0 - y / z * scale;
            } else {
                // behind the player: stick to the left or right edge
                sx = x >= 0 ? w : 0;
                sy = h / 2.0;
            }
            int ix = (int) Math.max(20, Math.min(w - 20, sx));
            int iy = (int) Math.max(20, Math.min(h - 40, sy));

            String label = f.count() + " шт."
                    + (Settings.FINDER_DISTANCE.on() ? " (" + (int) d.length() + " м)" : "");
            int tw = client.font.width(label);
            int tx = Math.max(2, Math.min(w - tw - 2, ix - tw / 2));
            g.fill(ix - 10, iy - 10, ix + 10, iy + 10, 0x90000000);
            g.item(ChestFinder.target, ix - 8, iy - 8);
            g.fill(tx - 2, iy + 11, tx + tw + 2, iy + 22, 0x90000000);
            g.text(client.font, label, tx, iy + 13, 0xFFFFFFFF);
        }
    }

    private static void circle(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }
}
