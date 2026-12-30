package com.example.waypoints;

import com.example.helpers.Settings;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class Waypoints implements ClientModInitializer {
    static final List<Waypoint> list = new ArrayList<>();
    private static Path file;
    private static long nextTeleport;
    private boolean wasDead;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("waypoints", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.waypoints.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            trackDeath(client);
            while (key.consumeClick()) {
                if (client.player != null && Settings.WAYPOINTS.on()) {
                    load(client);
                    client.gui.setScreen(new WaypointScreen(0));
                }
            }
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> client.execute(() -> load(client)));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            list.clear();
            file = null;
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("waypoints", "marks"), this::draw);
    }

    /** Keeps one mark at the last place of death and removes it once the player gets back. */
    private void trackDeath(Minecraft client) {
        if (client.player == null || client.level == null) return;
        boolean dead = client.player.isDeadOrDying();
        if (Settings.WAYPOINTS.on() && Settings.WAYPOINTS_DEATH.on()) {
            var pos = client.player.blockPosition();
            if (dead && !wasDead) {
                load(client);
                list.removeIf(Waypoint::isDeath);
                list.add(0, new Waypoint(Waypoint.DEATH, 0, dimension(), pos.getX(), pos.getY(), pos.getZ(), true));
                save();
            } else if (!dead && !wasDead && list.removeIf(m -> m.isDeath() && m.dimension().equals(dimension())
                    && pos.distSqr(new net.minecraft.core.BlockPos(m.x(), m.y(), m.z())) <= 9)) {
                save();
            }
        }
        wasDead = dead;
    }

    /** One file per world or server. */
    private static void load(Minecraft client) {
        if (file != null) return;
        IntegratedServer server = client.getSingleplayerServer();
        String world = server != null
                ? "world_" + server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
                : client.getCurrentServer() != null ? "server_" + client.getCurrentServer().ip : "other";
        file = FabricLoader.getInstance().getConfigDir().resolve("helpers-waypoints")
                .resolve(world.replaceAll("[^\\p{L}\\p{N}._ -]", "_") + ".txt");
        list.clear();
        try {
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file)) list.add(Waypoint.load(line));
            }
        } catch (IOException | RuntimeException e) {
            file = null; // don't overwrite a file that could not be read
        }
    }

    static void save() {
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, list.stream().map(Waypoint::save).toList());
        } catch (IOException ignored) {
            // the marks stay until the game is closed
        }
    }

    static String dimension() {
        return Minecraft.getInstance().level.dimension().identifier().toString();
    }

    private static void say(String text) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) client.player.sendOverlayMessage(Component.literal(text));
    }

    /** Balance: costs XP levels depending on distance, then has to recharge. */
    static void teleport(Waypoint mark) {
        Minecraft client = Minecraft.getInstance();
        IntegratedServer server = client.getSingleplayerServer();
        if (server == null || !Settings.WAYPOINTS_TP.on()) {
            say("Телепорт доступен только в одиночной игре");
            return;
        }
        boolean creative = client.player.isCreative();
        if (mark.isDeath() && !creative && !Settings.WAYPOINTS_DEATH_TP.on()) {
            say("Телепорт к месту смерти выключен в настройках");
            return;
        }
        long wait = (nextTeleport - System.currentTimeMillis()) / 1000;
        if (!creative && wait > 0) {
            say("Телепорт перезаряжается: " + wait + " с");
            return;
        }
        boolean sameDimension = mark.dimension().equals(dimension());
        double distance = Math.sqrt(client.player.distanceToSqr(mark.x() + 0.5, mark.y(), mark.z() + 0.5));
        int cost = creative || !Settings.WAYPOINTS_COST.on() ? 0
                : 1 + (sameDimension ? (int) (distance / 500) : 3);
        UUID id = client.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) return;
            if (player.experienceLevel < cost) {
                client.execute(() -> say("Нужно уровней опыта: " + cost));
                return;
            }
            for (ServerLevel level : server.getAllLevels()) {
                if (!level.dimension().identifier().toString().equals(mark.dimension())) continue;
                player.teleportTo(level, mark.x() + 0.5, mark.y(), mark.z() + 0.5,
                        Set.of(), player.getYRot(), player.getXRot(), true);
                if (cost > 0) player.giveExperienceLevels(-cost);
                nextTeleport = System.currentTimeMillis() + Settings.WAYPOINTS_COOLDOWN.number() * 1000L;
                return;
            }
        });
    }

    private void draw(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || client.level == null || !Settings.WAYPOINTS.on() || list.isEmpty()) return;

        float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 forward = player.getViewVector(pt);
        double yaw = Math.toRadians(player.getViewYRot(pt));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        int w = g.guiWidth(), h = g.guiHeight();
        double scale = h / 2.0 / Math.tan(Math.toRadians(com.example.zoom.Zoom.fov()) / 2.0);
        String dimension = dimension();

        for (Waypoint mark : list) {
            if (!mark.visible() || !mark.dimension().equals(dimension)) continue;
            Vec3 d = new Vec3(mark.x() + 0.5, mark.y() + 1, mark.z() + 0.5).subtract(eye);
            // too far: not drawn, but the mark itself is kept
            if (!mark.isDeath() && d.length() > Settings.WAYPOINTS_RANGE.number()) continue;
            double depth = d.dot(forward);
            if (depth < 0.05) continue;
            int x = (int) (w / 2.0 + d.dot(right) / depth * scale);
            int y = (int) (h / 2.0 - d.dot(up) / depth * scale);
            if (x < 0 || y < 0 || x > w || y > h) continue;

            float size = new float[]{1.0f, 0.75f, 0.55f}[Settings.WAYPOINTS_SIZE.index()];
            String label = mark.name() + (Settings.WAYPOINTS_DISTANCE.on() ? " " + (int) d.length() + " м" : "");
            int half = client.font.width(label) / 2;
            g.fill(x - 3, y - 3, x + 3, y + 3, 0xC0000000);
            g.fill(x - 2, y - 2, x + 2, y + 2, Waypoint.COLORS[mark.color()]);
            // the label is drawn around (0, 0) and scaled down above the dot
            g.pose().pushMatrix();
            g.pose().translate((float) x, (float) (y - 5));
            g.pose().scale(size, size);
            g.fill(-half - 2, -11, half + 2, 0, 0x90000000);
            g.text(client.font, label, -half, -9, Waypoint.COLORS[mark.color()]);
            g.pose().popMatrix();
        }
    }
}
