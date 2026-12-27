package com.example.invsorter;

import com.example.helpers.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.HopperMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Sorts using ordinary clicks, so it also works on servers. */
final class Sorter {
    static boolean isStorage(AbstractContainerMenu menu) {
        return menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu
                || menu instanceof HopperMenu || menu instanceof DispenserMenu;
    }

    /** Player main inventory (without hotbar, armor, offhand) or the storage part. */
    static void sort(AbstractContainerMenu menu, boolean playerPart) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gameMode == null || !menu.getCarried().isEmpty()) return;

        List<Slot> slots = new ArrayList<>();
        for (Slot slot : menu.slots) {
            boolean own = slot.container instanceof Inventory;
            boolean wanted = playerPart
                    ? own && slot.getContainerSlot() >= (Settings.SORT_HOTBAR.on() ? 0 : 9) && slot.getContainerSlot() < 36
                    : !own && isStorage(menu);
            // clicking bundles would put items inside them, so they stay where they are
            if (wanted && !(slot.getItem().getItem() instanceof BundleItem)) slots.add(slot);
        }

        // 1. merge partial stacks
        for (int i = 0; i < slots.size(); i++) {
            for (int j = i + 1; j < slots.size(); j++) {
                ItemStack a = slots.get(i).getItem();
                ItemStack b = slots.get(j).getItem();
                if (a.isEmpty() || a.getCount() >= a.getMaxStackSize()) break;
                if (!ItemStack.isSameItemSameComponents(a, b)) continue;
                click(client, menu, slots.get(j));
                click(client, menu, slots.get(i));
                if (!menu.getCarried().isEmpty()) click(client, menu, slots.get(j));
            }
        }

        // 2. put stacks in order
        List<ItemStack> order = new ArrayList<>();
        for (Slot slot : slots) {
            if (!slot.getItem().isEmpty()) order.add(slot.getItem().copy());
        }
        order.sort(SortMode.current.comparator());

        for (int i = 0; i < order.size(); i++) {
            ItemStack target = order.get(i);
            if (same(slots.get(i).getItem(), target)) continue;
            for (int j = i + 1; j < slots.size(); j++) {
                if (!same(slots.get(j).getItem(), target)) continue;
                click(client, menu, slots.get(j));
                click(client, menu, slots.get(i));
                if (!menu.getCarried().isEmpty()) click(client, menu, slots.get(j));
                if (same(slots.get(i).getItem(), target)) break;
            }
        }
    }

    private static boolean same(ItemStack a, ItemStack b) {
        return a.getCount() == b.getCount() && ItemStack.isSameItemSameComponents(a, b);
    }

    private static void click(Minecraft client, AbstractContainerMenu menu, Slot slot) {
        client.gameMode.handleContainerInput(menu.containerId, slot.index, 0, ContainerInput.PICKUP, client.player);
    }
}
