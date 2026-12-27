package com.example.quickmove;

import com.example.helpers.Settings;
import net.minecraft.world.item.Item;
import com.example.helpers.mixin.ScreenAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

import java.util.HashSet;
import java.util.Set;

public class QuickMove implements ClientModInitializer {
    /** Slots already handled during the current drag. */
    private final Set<Slot> done = new HashSet<>();
    private boolean dragging;
    /** Item under the cursor when the drag started. */
    private Item firstItem;

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> container)) return;
            if (screen instanceof CreativeModeInventoryScreen) return;
            ScreenAccessor access = (ScreenAccessor) container;
            AbstractContainerMenu menu = container.getMenu();

            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                done.clear();
                // start only with Shift and an empty cursor
                firstItem = null;
                dragging = Settings.MOVE.on() && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                        && event.hasShiftDown() && menu.getCarried().isEmpty();
                if (dragging) {
                    // the first slot is moved by the game itself
                    Slot first = slotAt(access, menu, event.x(), event.y());
                    if (first != null) {
                        done.add(first);
                        if (first.hasItem()) firstItem = first.getItem().getItem();
                    }
                }
                return true;
            });

            ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> {
                if (!dragging || event.button() != InputConstants.MOUSE_BUTTON_LEFT
                        || !event.hasShiftDown()) return true;
                // check the whole path, so fast movements don't skip slots
                int steps = (int) (Math.max(Math.abs(dx), Math.abs(dy)) / 4) + 1;
                for (int i = 0; i <= steps; i++) {
                    double t = (double) i / steps;
                    Slot slot = slotAt(access, menu, event.x() - dx * (1 - t), event.y() - dy * (1 - t));
                    if (slot == null || !done.add(slot) || !slot.hasItem()) continue;
                    if (firstItem == null) firstItem = slot.getItem().getItem();
                    if (Settings.MOVE_SAME.index() == 0 || slot.getItem().getItem() == firstItem) move(client, menu, slot);
                }
                return true;
            });
        });
    }

    private static Slot slotAt(ScreenAccessor access, AbstractContainerMenu menu, double mouseX, double mouseY) {
        double x = mouseX - access.helpers$left();
        double y = mouseY - access.helpers$top();
        for (Slot slot : menu.slots) {
            if (slot.isActive() && x >= slot.x - 1 && x < slot.x + 17 && y >= slot.y - 1 && y < slot.y + 17) {
                return slot;
            }
        }
        return null;
    }

    private static void move(Minecraft client, AbstractContainerMenu menu, Slot slot) {
        if (client.player == null || client.gameMode == null) return;
        if (!slot.hasItem() || !menu.getCarried().isEmpty()) return;
        client.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.QUICK_MOVE, client.player);
    }
}
