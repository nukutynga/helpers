package com.example.lightview;

import com.example.helpers.Settings;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class LightView implements ClientModInitializer {
    private static final int HEIGHT = 5;
    private static final double NEAR = 0.05;

    private record Mark(BlockPos pos, boolean red) {}

    private boolean enabled;
    private boolean throughWalls;
    private int timer;
    private List<Mark> marks = List.of();

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("lightview", "main"));
        KeyMapping toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lightview.toggle", InputConstants.Type.KEYBOARD, InputConstants.KEY_J, category));
        KeyMapping walls = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lightview.walls", InputConstants.Type.KEYBOARD, InputConstants.KEY_H, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null) return;
            while (toggle.consumeClick()) {
                enabled = !enabled;
                timer = 0;
                say(client, "Разметка освещения: " + (enabled ? "вкл" : "выкл"));
            }
            while (walls.consumeClick()) {
                throughWalls = !throughWalls;
                timer = 0;
                say(client, "Сквозь стены: " + (throughWalls ? "да" : "нет"));
            }
            if (!Settings.LIGHT.on()) enabled = false;
            if (!enabled) {
                marks = List.of();
            } else if (--timer <= 0) {
                timer = 5; // four updates per second
                marks = scan(client.level, client.player);
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            enabled = false;
            marks = List.of();
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("lightview", "marks"), this::draw);
    }

    private static void say(Minecraft client, String text) {
        client.player.sendOverlayMessage(Component.literal(text));
    }

    private List<Mark> scan(Level level, LocalPlayer player) {
        List<Mark> result = new ArrayList<>();
        BlockPos c = player.blockPosition();
        int radius = Settings.LIGHT_RADIUS.number();
        int maxMarks = Settings.LIGHT_MARKS.number();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-radius, -HEIGHT, -radius), c.offset(radius, HEIGHT, radius))) {
            if (!level.hasChunkAt(p) || !canSpawn(level, p)) continue;
            int block = level.getBrightness(LightLayer.BLOCK, p);
            if (level.dimension() == Level.NETHER) {
                // up to 7 most monsters spawn, up to 11 zombified piglins
                if (block <= 11) result.add(new Mark(p.immutable(), block <= 7));
            } else if (block == 0) {
                // sky light protects during the day only
                result.add(new Mark(p.immutable(), level.getBrightness(LightLayer.SKY, p) <= 7));
            }
        }
        result.sort(Comparator.comparingDouble(m -> m.pos.distSqr(c)));

        Vec3 eye = player.getEyePosition();
        List<Mark> shown = new ArrayList<>();
        int rays = 0;
        for (Mark mark : result) {
            // rays are the slow part of the scan, so their number is capped too
            if (!mark.red && !Settings.LIGHT_YELLOW.on()) continue;
            if (shown.size() >= maxMarks || rays >= 300) break;
            if (!throughWalls) {
                rays++;
                Vec3 target = new Vec3(mark.pos.getX() + 0.5, mark.pos.getY() + 0.1, mark.pos.getZ() + 0.5);
                var hit = level.clip(new ClipContext(eye, target,
                        ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.MISS) continue;
            }
            shown.add(mark);
        }
        return shown;
    }

    /** A solid floor and two blocks of free space above it. */
    private static boolean canSpawn(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.getCollisionShape(level, pos).isEmpty() || !state.getFluidState().isEmpty()) return false;
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (name.contains("rail") || state.isSignalSource()) return false;

        BlockPos above = pos.above();
        if (!level.getBlockState(above).getCollisionShape(level, above).isEmpty()) return false;

        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP)) return false;
        String ground = BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getPath();
        return !(ground.equals("bedrock") || ground.equals("barrier")
                || ground.contains("glass") || ground.contains("leaves"));
    }

    private void draw(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || marks.isEmpty()) return;

        float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 forward = player.getViewVector(pt);
        double yaw = Math.toRadians(player.getViewYRot(pt));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        double scale = g.guiHeight() / 2.0 / Math.tan(Math.toRadians(com.example.zoom.Zoom.fov()) / 2.0);

        int w = g.guiWidth(), h = g.guiHeight();
        int crossDistance = Settings.LIGHT_CROSS.number();
        for (Mark mark : marks) {
            double x = mark.pos.getX(), y = mark.pos.getY() + 0.02, z = mark.pos.getZ();
            Vec3 d = new Vec3(x + 0.5, y, z + 0.5).subtract(eye);
            double depth = d.dot(forward);
            if (depth < NEAR) continue;
            double sx = w / 2.0 + d.dot(right) / depth * scale;
            double sy = h / 2.0 - d.dot(up) / depth * scale;
            if (sx < -20 || sy < -20 || sx > w + 20 || sy > h + 20) continue;

            double distance = d.length();
            // far marks become more transparent
            int alpha = (int) Math.max(90, Math.min(230, 230 - (distance - crossDistance) * 22));
            int color = (alpha << 24) | (mark.red ? 0xFF2A2A : 0xFFDD22);

            if (distance > crossDistance) {
                int px = (int) sx, py = (int) sy;
                int size = mark.red ? 3 : 2;
                g.fill(px - 1, py - 1, px - 1 + size, py - 1 + size, color);
                continue;
            }
            // red: a diagonal cross, yellow: a plus, so they differ not only by color
            double[][] ends = mark.red
                    ? new double[][]{{0.3, 0.3, 0.7, 0.7}, {0.3, 0.7, 0.7, 0.3}}
                    : new double[][]{{0.5, 0.25, 0.5, 0.75}, {0.25, 0.5, 0.75, 0.5}};
            for (double[] e : ends) {
                Vec3 a = new Vec3(x + e[0], y, z + e[1]).subtract(eye);
                Vec3 b = new Vec3(x + e[2], y, z + e[3]).subtract(eye);
                double az = a.dot(forward), bz = b.dot(forward);
                if (az < NEAR || bz < NEAR) continue;
                line(g, w / 2.0 + a.dot(right) / az * scale, h / 2.0 - a.dot(up) / az * scale,
                        w / 2.0 + b.dot(right) / bz * scale, h / 2.0 - b.dot(up) / bz * scale, color);
            }
        }
    }

    /** One rotated rectangle per line instead of hundreds of single pixels. */
    private static void line(GuiGraphicsExtractor g, double x0, double y0, double x1, double y1, int color) {
        int length = (int) Math.round(Math.hypot(x1 - x0, y1 - y0));
        if (length < 1) return;
        g.pose().pushMatrix();
        g.pose().translate((float) x0, (float) y0);
        g.pose().rotate((float) Math.atan2(y1 - y0, x1 - x0));
        g.fill(0, 0, length, 1, color);
        g.pose().popMatrix();
    }
}
