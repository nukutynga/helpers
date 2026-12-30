package com.example.waypoints;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class RenameScreen extends Screen {
    private final int index;
    private final int page;

    RenameScreen(int index, int page) {
        super(Component.literal("Переименовать метку"));
        this.index = index;
        this.page = page;
    }

    @Override
    protected void init() {
        Waypoint mark = Waypoints.list.get(index);
        EditBox name = new EditBox(font, width / 2 - 100, height / 2 - 30, 200, 20, Component.literal("Название"));
        name.setMaxLength(24);
        name.setValue(mark.name());
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> {
            if (!name.getValue().isBlank()) {
                Waypoints.list.set(index, new Waypoint(name.getValue().trim(), mark.color(), mark.dimension(),
                        mark.x(), mark.y(), mark.z(), mark.visible()));
                Waypoints.save();
            }
            minecraft.gui.setScreen(new WaypointScreen(page));
        }).bounds(width / 2 - 100, height / 2, 98, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Отмена"),
                        b -> minecraft.gui.setScreen(new WaypointScreen(page)))
                .bounds(width / 2 + 2, height / 2, 98, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
