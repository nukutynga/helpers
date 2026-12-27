package com.example.chestfinder;

import com.example.helpers.Settings;
import com.example.helpers.mixin.ScreenAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChestFinder implements ClientModInitializer {

    /** Contents of containers the player has opened (used on multiplayer servers). */
    private final Map<ResourceKey<Level>, Map<Storage, Map<Item, Integer>>> memory = new HashMap<>();
    private BlockPos lastClicked;

    static List<Found> found = List.of();
    static ItemStack target = ItemStack.EMPTY;
    static ResourceKey<Level> foundIn;
    static long until;

    record Found(Storage storage, int count) {}

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("chestfinder", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.chestfinder.find", InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));

        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide()) lastClicked = hit.getBlockPos().immutable();
            return InteractionResult.PASS;
        });

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) return;
            ScreenKeyboardEvents.afterKeyPress(screen).register((s, event) -> {
                if (key.matches(event)) search(client, containerScreen);
            });
            ScreenEvents.remove(screen).register(s -> remember(client, containerScreen));
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            memory.clear();
            found = List.of();
            lastClicked = null;
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("chestfinder", "markers"), Markers::draw);
    }

    private void remember(Minecraft client, AbstractContainerScreen<?> screen) {
        if (client.level == null || client.player == null || lastClicked == null) return;
        if (!Storage.isStorage(client.level.getBlockEntity(lastClicked))) return;

        Map<Item, Integer> items = new HashMap<>();
        int containerSlots = 0;
        for (Slot slot : screen.getMenu().slots) {
            if (slot.container instanceof Inventory) continue;
            containerSlots++;
            ItemStack stack = slot.getItem();
            if (!stack.isEmpty()) items.merge(stack.getItem(), stack.getCount(), Integer::sum);
        }
        // chests, barrels and shulkers have 27 or 54 slots
        if (containerSlots != 27 && containerSlots != 54) return;
        memory.computeIfAbsent(client.level.dimension(), d -> new HashMap<>())
                .put(Storage.of(client.level, lastClicked), items);
    }

    private void search(Minecraft client, AbstractContainerScreen<?> screen) {
        if (!Settings.FINDER.on()) return;
        SlotWidget hovered = ((ScreenAccessor) screen).helpers$hoveredSlot();
        if (hovered == null || !hovered.slot().hasItem() || client.level == null || client.player == null) return;

        ItemStack wanted = hovered.slot().getItem().copyWithCount(1);
        Item item = wanted.getItem();
        ResourceKey<Level> dimension = client.level.dimension();
        BlockPos center = client.player.blockPosition();

        remember(client, screen); // include the currently open chest
        client.player.closeContainer();

        IntegratedServer server = client.getSingleplayerServer();
        if (server == null) {
            show(client, wanted, dimension, fromMemory(client, dimension, item));
            return;
        }
        server.execute(() -> {
            List<Found> result = scan(server.getLevel(dimension), center, item);
            client.execute(() -> show(client, wanted, dimension, result));
        });
    }

    /** Singleplayer: read real contents of all loaded storage blocks around the player. */
    private static List<Found> scan(ServerLevel level, BlockPos center, Item item) {
        Map<Storage, Integer> totals = new HashMap<>();
        int radius = Settings.FINDER_RADIUS.number();
        if (level == null) return List.of();
        int cx = SectionPos.blockToSectionCoord(center.getX());
        int cz = SectionPos.blockToSectionCoord(center.getZ());
        for (int x = cx - radius; x <= cx + radius; x++) {
            for (int z = cz - radius; z <= cz + radius; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!Storage.isStorage(be) || !(be instanceof Container container)) continue;
                    // don't generate loot in chests nobody has opened yet
                    if (be instanceof RandomizableContainer loot && loot.getLootTable() != null) continue;
                    int count = Storage.count(container).getOrDefault(item, 0);
                    if (count > 0) totals.merge(Storage.of(level, be.getBlockPos()), count, Integer::sum);
                }
            }
        }
        List<Found> result = new ArrayList<>();
        totals.forEach((storage, count) -> result.add(new Found(storage, count)));
        return result;
    }

    private List<Found> fromMemory(Minecraft client, ResourceKey<Level> dimension, Item item) {
        List<Found> result = new ArrayList<>();
        Map<Storage, Map<Item, Integer>> known = memory.getOrDefault(dimension, Map.of());
        known.forEach((storage, items) -> {
            // skip broken chests (only checkable while the chunk is loaded)
            if (client.level.hasChunkAt(storage.first())
                    && !Storage.isStorage(client.level.getBlockEntity(storage.first()))) return;
            int count = items.getOrDefault(item, 0);
            if (count > 0) result.add(new Found(storage, count));
        });
        return result;
    }

    private static void show(Minecraft client, ItemStack wanted, ResourceKey<Level> dimension, List<Found> result) {
        target = wanted;
        foundIn = dimension;
        found = result;
        until = System.currentTimeMillis() + Settings.FINDER_TIME.number() * 1000L;
        if (result.isEmpty() && client.player != null) {
            client.player.sendOverlayMessage(Component.literal("Не найдено в сундуках"));
        }
    }
}
