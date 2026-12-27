package com.example.invsorter;

import com.example.helpers.Settings;
import com.example.helpers.mixin.ScreenAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

public class InvSorter implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("invsorter", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.invsorter.sort", InputConstants.Type.MOUSE, InputConstants.MOUSE_BUTTON_MIDDLE, category));

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;
            // the creative menu works differently, leave it alone
            if (screen instanceof CreativeModeInventoryScreen || !Settings.SORT.on()) return;
            ScreenAccessor access = (ScreenAccessor) container;
            AbstractContainerMenu menu = container.getMenu();

            Button sort = Button.builder(Component.literal("Сорт"),
                            b -> Sorter.sort(menu, !Sorter.isStorage(menu)))
                    .bounds(0, 0, 32, 14).build();
            Button mode = Button.builder(Component.literal(SortMode.current.label), b -> {
                        SortMode.next();
                        b.setMessage(Component.literal(SortMode.current.label));
                        b.setTooltip(Tooltip.create(Component.literal(SortMode.current.hint)));
                    })
                    .bounds(0, 0, 44, 14).build();
            mode.setTooltip(Tooltip.create(Component.literal(SortMode.current.hint)));
            place(access, sort, mode);
            if (Settings.SORT_BUTTONS.on()) {
                Screens.getWidgets(screen).add(sort);
                Screens.getWidgets(screen).add(mode);
            }
            // the recipe book moves the window, so the buttons follow it
            ScreenEvents.afterTick(screen).register(s -> place(access, sort, mode));

            // key or mouse button: sorts the part under the cursor
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
                if (!key.matches(event)) return true;
                return !sortHovered(access, menu);
            });
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                if (!key.matchesMouse(event)) return true;
                return !sortHovered(access, menu);
            });
        });
    }

    private static void place(ScreenAccessor access, Button sort, Button mode) {
        int right = access.helpers$left() + access.helpers$width();
        int y = Math.max(0, access.helpers$top() - 16);
        sort.setX(right - 78);
        sort.setY(y);
        mode.setX(right - 44);
        mode.setY(y);
    }

    /** @return true if the input was used for sorting */
    private static boolean sortHovered(ScreenAccessor access, AbstractContainerMenu menu) {
        if (!Settings.SORT.on()) return false;
        SlotWidget hovered = access.helpers$hoveredSlot();
        if (hovered == null) return false;
        boolean own = hovered.slot().container instanceof Inventory;
        if (!own && !Sorter.isStorage(menu)) return false;
        Sorter.sort(menu, own);
        return true;
    }
}
