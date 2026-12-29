package com.example.helpers.client;

import com.example.helpers.Settings;
import com.example.invsorter.SortMode;
import com.example.multimine.client.MultiMineClient;
import com.example.multimine.client.SettingsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** module == null is the main list, otherwise the settings of that module. */
final class Menu extends Screen {
    private final String module;

    Menu(String module) {
        super(Component.literal("Helpers"));
        this.module = module;
    }

    @Override
    protected void init() {
        int y = Math.max(4, height / 2 - 90);
        if (module == null) {
            int i = 0;
            for (Settings s : Settings.values()) {
                if (!s.name().equalsIgnoreCase(s.module)) continue;
                int x = i % 2 == 0 ? width / 2 - 202 : width / 2 + 2;
                int row = y + (i / 2) * 24;
                toggle(s, x, row, 136);
                addRenderableWidget(Button.builder(Component.literal("Настроить"), b -> open(s.module))
                        .bounds(x + 138, row, 62, 20).build());
                i++;
            }
            y += ((i + 1) / 2) * 24;
            addRenderableWidget(Button.builder(Component.literal("Готово"), b -> onClose())
                    .bounds(width / 2 - 100, y + 8, 200, 20).build());
            return;
        }
        for (Settings s : Settings.values()) {
            if (!s.module.equals(module)) continue;
            toggle(s, width / 2 - 110, y, 220);
            y += 22;
        }
        if (module.equals("sort")) {
            addRenderableWidget(Button.builder(Component.literal("Принцип: " + SortMode.current.hint), b -> {
                SortMode.next();
                b.setMessage(Component.literal("Принцип: " + SortMode.current.hint));
            }).bounds(width / 2 - 110, y, 220, 20).build());
            y += 22;
        }
        if (module.equals("multi")) {
            addRenderableWidget(Button.builder(Component.literal("Форма, лимит и остальное..."),
                    b -> minecraft.gui.setScreen(new SettingsScreen(MultiMineClient.CONFIG)))
                    .bounds(width / 2 - 110, y, 220, 20).build());
            y += 22;
        }
        addRenderableWidget(Button.builder(Component.literal("Сбросить"), b -> {
            Settings.reset(module);
            rebuildWidgets();
        }).bounds(width / 2 - 110, y + 6, 108, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> open(null))
                .bounds(width / 2 + 2, y + 6, 108, 20).build());
    }

    private void open(String next) {
        minecraft.gui.setScreen(new Menu(next));
    }

    private void toggle(Settings s, int x, int y, int w) {
        addRenderableWidget(Button.builder(label(s), b -> {
            s.next();
            b.setMessage(label(s));
        }).bounds(x, y, w, 20).build());
    }

    private static Component label(Settings s) {
        return Component.literal(s.title + ": " + s.choices[s.index()]);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
