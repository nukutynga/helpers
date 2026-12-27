package com.example.multimine.client;

import com.example.multimine.Config;
import com.example.multimine.Option;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class SettingsScreen extends Screen {
    private final Config config;

    public SettingsScreen(Config config) {
        super(Component.literal("MultiMine"));
        this.config = config;
    }

    @Override
    protected void init() {
        Option[] options = Option.values();
        int w = Math.min(200, width / 2 - 8);
        int top = Math.max(4, height / 2 - 100);
        for (int i = 0; i < options.length; i++) {
            Option o = options[i];
            int x = i % 2 == 0 ? width / 2 - w - 2 : width / 2 + 2;
            addRenderableWidget(Button.builder(label(o), b -> {
                config.set(o, config.get(o) + 1);
                config.save();
                b.setMessage(label(o));
            }).bounds(x, top + (i / 2) * 22, w, 20).build());
        }
        int bottom = top + ((options.length + 1) / 2) * 22 + 6;
        addRenderableWidget(Button.builder(Component.literal("Сбросить"), b -> {
            config.reset();
            config.save();
            rebuildWidgets();
        }).bounds(width / 2 - w - 2, bottom, w, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Готово"), b -> onClose())
                .bounds(width / 2 + 2, bottom, w, 20).build());
    }

    private Component label(Option o) {
        return Component.literal(o.title + ": " + o.choices[config.get(o)]);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
