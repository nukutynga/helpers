package com.example.orescanner;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

public class OreScanner implements ModInitializer {
    static final List<Item> SCANNERS = new ArrayList<>();

    @Override
    public void onInitialize() {
        register("copper_scanner", 1);
        register("gold_scanner", 2);
        register("diamond_scanner", 3);
        PayloadTypeRegistry.clientboundPlay().register(Pulse.TYPE, Pulse.CODEC);
        // show the scanners in the creative inventory and its search
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(output -> SCANNERS.forEach(output::accept));
    }

    private static void register(String name, int tier) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("orescanner", name));
        Item item = new ScannerItem(tier, new Item.Properties().setId(key).stacksTo(1));
        SCANNERS.add(Registry.register(BuiltInRegistries.ITEM, key, item));
    }
}
