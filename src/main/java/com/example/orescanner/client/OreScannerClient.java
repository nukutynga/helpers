package com.example.orescanner.client;

import com.example.helpers.Settings;
import com.example.orescanner.Pulse;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Draws the outline of every vein on the HUD, so it shows through stone, and fades it out. */
public class OreScannerClient implements ClientModInitializer {
    private record Edge(Vec3 a, Vec3 b, int color) {}

    private static final double NEAR = 0.05;
    private List<Edge> edges = List.of();
    private long start;
    private long length;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Pulse.TYPE, (pulse, context) -> {
            edges = outline(pulse.hits());
            start = System.currentTimeMillis();
            length = pulse.ticks() * 50L;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> edges = List.of());
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("orescanner", "outline"), this::draw);
    }

    /** Keeps only the outer edges of each group of blocks, without the inner grid. */
    private static List<Edge> outline(List<Pulse.Hit> hits) {
        Map<Integer, Set<BlockPos>> groups = new HashMap<>();
        for (Pulse.Hit hit : hits) groups.computeIfAbsent(hit.color(), c -> new HashSet<>()).add(hit.pos());

        List<Edge> result = new ArrayList<>();
        groups.forEach((color, blocks) -> {
            for (int axis = 0; axis < 3; axis++) {
                int u = (axis + 1) % 3, v = (axis + 2) % 3;
                Set<BlockPos> seen = new HashSet<>();
                for (BlockPos block : blocks) {
                    for (int i = 0; i < 4; i++) {
                        BlockPos corner = move(move(block, u, i & 1), v, i >> 1);
                        if (!seen.add(corner)) continue;
                        // the four blocks around this edge
                        boolean a = blocks.contains(corner);
                        boolean b = blocks.contains(move(corner, u, -1));
                        boolean c = blocks.contains(move(corner, v, -1));
                        boolean d = blocks.contains(move(move(corner, u, -1), v, -1));
                        int n = (a ? 1 : 0) + (b ? 1 : 0) + (c ? 1 : 0) + (d ? 1 : 0);
                        if (n == 1 || n == 3 || (n == 2 && a == d)) {
                            result.add(new Edge(Vec3.atLowerCornerOf(corner),
                                    Vec3.atLowerCornerOf(move(corner, axis, 1)), color));
                        }
                    }
                }
            }
        });
        return result;
    }

    private static BlockPos move(BlockPos p, int axis, int by) {
        return p.offset(axis == 0 ? by : 0, axis == 1 ? by : 0, axis == 2 ? by : 0);
    }

    private void draw(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        long age = System.currentTimeMillis() - start;
        if (player == null || !Settings.SCANNER.on() || edges.isEmpty() || age >= length) return;
        // full brightness, then a smooth fade during the last half
        int alpha = (int) (220 * Math.min(1.0, 2.0 * (length - age) / length))
                * Settings.SCANNER_ALPHA.number() / 100;
        if (alpha < 8) return;

        float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 forward = player.getViewVector(pt);
        double yaw = Math.toRadians(player.getViewYRot(pt));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        double scale = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(com.example.zoom.Zoom.fov()) / 2.0);

        for (Edge edge : edges) {
            Vec3 da = edge.a.subtract(eye), db = edge.b.subtract(eye);
            Vec3 a = new Vec3(da.dot(right), da.dot(up), da.dot(forward));
            Vec3 b = new Vec3(db.dot(right), db.dot(up), db.dot(forward));
            line(g, a, b, scale, (edge.color & 0xFFFFFF) | (alpha << 24));
        }
    }

    private static void line(GuiGraphicsExtractor g, Vec3 a, Vec3 b, double scale, int color) {
        if (a.z < NEAR && b.z < NEAR) return;
        if (a.z < NEAR) a = a.lerp(b, (NEAR - a.z) / (b.z - a.z));
        if (b.z < NEAR) b = b.lerp(a, (NEAR - b.z) / (a.z - b.z));
        int w = g.guiWidth(), h = g.guiHeight();
        double x0 = w / 2.0 + a.x / a.z * scale, y0 = h / 2.0 - a.y / a.z * scale;
        double x1 = w / 2.0 + b.x / b.z * scale, y1 = h / 2.0 - b.y / b.z * scale;
        // one rotated rectangle per line is far cheaper than single pixels
        int size = (int) Math.min(2000, Math.round(Math.hypot(x1 - x0, y1 - y0)));
        if (size < 1) return;
        g.pose().pushMatrix();
        g.pose().translate((float) x0, (float) y0);
        g.pose().rotate((float) Math.atan2(y1 - y0, x1 - x0));
        g.fill(0, 0, size, 1, color);
        g.pose().popMatrix();
    }
}
