package com.example.multimine.client;

import com.example.helpers.Settings;
import com.example.multimine.Config;
import com.example.multimine.Finder;
import com.example.multimine.Option;
import com.example.multimine.Sync;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class MultiMineClient implements ClientModInitializer {
    public static final Config CONFIG = Config.load();
    private boolean toggled;
    private boolean active;
    private Sync sent;
    private List<BlockPos> preview = List.of();

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("multimine", "main"));
        KeyMapping mine = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.multimine.mine", InputConstants.Type.KEYBOARD, InputConstants.KEY_V, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null) return;
            while (mine.consumeClick()) toggled = !toggled;
            boolean now = Settings.MULTI.on() && (CONFIG.is(Option.MODE, 1) ? toggled : mine.isDown());

            if (!ClientPlayNetworking.canSend(Sync.TYPE)) {
                if (now && !active) say(client, "MultiMine не установлен на сервере");
                active = now;
                preview = List.of();
                return;
            }
            Sync sync = new Sync(now, CONFIG.copy());
            if (!sync.equals(sent)) {
                ClientPlayNetworking.send(sync);
                sent = sync;
            }
            active = now;
            preview = now && CONFIG.is(Option.PREVIEW, 1) ? lookAt(client) : List.of();
            if (now) {
                say(client, "MultiMine: " + Option.SHAPE.choices[CONFIG.get(Option.SHAPE)]
                        + (preview.isEmpty() ? "" : ", блоков: " + preview.size()));
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            sent = null;
            toggled = false;
            preview = List.of();
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("multimine", "preview"), this::draw);
    }

    private static void say(Minecraft client, String text) {
        client.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(text));
    }

    private List<BlockPos> lookAt(Minecraft client) {
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return List.of();
        }
        BlockPos origin = hit.getBlockPos();
        List<BlockPos> blocks = new ArrayList<>(Finder.find(
                client.level, client.player, origin, client.level.getBlockState(origin), CONFIG));
        blocks.add(origin);
        return blocks;
    }

    /** A dot in the middle of every block that is going to be broken. */
    private void draw(GuiGraphicsExtractor g) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (player == null || preview.isEmpty()) return;

        float pt = client.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 eye = player.getEyePosition(pt);
        Vec3 forward = player.getViewVector(pt);
        double yaw = Math.toRadians(player.getViewYRot(pt));
        Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 up = right.cross(forward);
        int w = g.guiWidth(), h = g.guiHeight();
        double scale = h / 2.0 / Math.tan(Math.toRadians(com.example.zoom.Zoom.fov()) / 2.0);
        int color = new int[]{0xFF33FF66, 0xFFFFDD33, 0xFF33CCFF, 0xFFFF4444, 0xFFFFFFFF}[CONFIG.get(Option.COLOR)];

        for (BlockPos pos : preview) {
            Vec3 d = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).subtract(eye);
            double depth = d.dot(forward);
            if (depth < 0.05) continue;
            int x = (int) Math.round(w / 2.0 + d.dot(right) / depth * scale);
            int y = (int) Math.round(h / 2.0 - d.dot(up) / depth * scale);
            g.fill(x - 2, y - 2, x + 2, y + 2, 0xC0000000);
            g.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }
}
