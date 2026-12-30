package com.example.waypoints;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class WaypointScreen extends Screen {
    private static final int PER_PAGE = 5;
    private static int color;
    private final int page;

    WaypointScreen(int page) {
        super(Component.literal("Метки"));
        this.page = page;
    }

    @Override
    protected void init() {
        int left = width / 2 - 155;
        int y = Math.max(8, height / 2 - 90);

        EditBox name = new EditBox(font, left, y, 130, 20, Component.literal("Название"));
        name.setMaxLength(24);
        name.setHint(Component.literal("Название"));
        addRenderableWidget(name);
        button(Waypoint.COLOR_NAMES[color], left + 134, y, 80, b -> {
            color = (color + 1) % Waypoint.COLORS.length;
            b.setMessage(Component.literal(Waypoint.COLOR_NAMES[color]));
        });
        button("Добавить тут", left + 218, y, 92, b -> {
            var pos = minecraft.player.blockPosition();
            String text = name.getValue().isBlank() ? "Метка " + (Waypoints.list.size() + 1) : name.getValue().trim();
            Waypoints.list.add(new Waypoint(text, color, Waypoints.dimension(), pos.getX(), pos.getY(), pos.getZ(), true));
            Waypoints.save();
            show((Waypoints.list.size() - 1) / PER_PAGE);
        });
        y += 28;

        for (int i = page * PER_PAGE; i < Math.min(Waypoints.list.size(), (page + 1) * PER_PAGE); i++) {
            int index = i;
            Waypoint mark = Waypoints.list.get(i);
            String title = (mark.visible() ? "" : "[скрыта] ") + mark.name()
                    + " (" + mark.x() + " " + mark.y() + " " + mark.z() + ")";
            button(title, left, y, 226, b -> {
                Waypoints.list.set(index, new Waypoint(mark.name(), mark.color(), mark.dimension(),
                        mark.x(), mark.y(), mark.z(), !mark.visible()));
                Waypoints.save();
                show(page);
            });
            if (!mark.isDeath()) {
                button("✎", left + 230, y, 20, b -> minecraft.gui.setScreen(new RenameScreen(index, page)));
            }
            button("ТП", left + 254, y, 32, b -> {
                onClose();
                Waypoints.teleport(mark);
            });
            button("X", left + 290, y, 20, b -> {
                Waypoints.list.remove(index);
                Waypoints.save();
                show(0);
            });
            y += 22;
        }

        int bottom = Math.max(8, height / 2 - 90) + 28 + PER_PAGE * 22 + 6;
        int pages = Math.max(1, (Waypoints.list.size() + PER_PAGE - 1) / PER_PAGE);
        button("<", left, bottom, 40, b -> show(Math.floorMod(page - 1, pages)));
        button("Готово", width / 2 - 60, bottom, 120, b -> onClose());
        button(">", left + 270, bottom, 40, b -> show((page + 1) % pages));
    }

    private void button(String text, int x, int y, int w, Button.OnPress action) {
        addRenderableWidget(Button.builder(Component.literal(text), action).bounds(x, y, w, 20).build());
    }

    private void show(int next) {
        minecraft.gui.setScreen(new WaypointScreen(next));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
