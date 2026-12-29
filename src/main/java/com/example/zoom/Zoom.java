package com.example.zoom;

import com.example.helpers.Settings;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class Zoom implements ClientModInitializer {
    private static boolean held;
    private static double current = 1;
    private static long last;
    private static Double savedSensitivity;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("zoom", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.zoom.zoom", InputConstants.Type.KEYBOARD, InputConstants.KEY_C, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            held = Settings.ZOOM.on() && key.isDown();
            var sensitivity = client.options.sensitivity();
            if (held && savedSensitivity == null) {
                savedSensitivity = sensitivity.get();
                sensitivity.set(savedSensitivity * Settings.ZOOM_SENS.number() / 100);
            } else if (!held && savedSensitivity != null) {
                sensitivity.set(savedSensitivity);
                savedSensitivity = null;
            }
        });
    }

    /** Called every frame by the camera: moves smoothly towards the wanted zoom. */
    public static float apply(float fov) {
        long now = System.nanoTime();
        double seconds = Math.min(0.1, (now - last) / 1e9);
        last = now;
        double wanted = held ? Settings.ZOOM_LEVEL.number() : 1;
        if (Settings.ZOOM_SMOOTH.on()) current += (wanted - current) * Math.min(1, seconds * 12);
        else current = wanted;
        return (float) (fov / current);
    }

    /** Field of view for drawing marks on the HUD, so they stay in place while zoomed. */
    public static double fov() {
        return Minecraft.getInstance().options.fov().get() / current;
    }
}
