package com.example.invsorter;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

public enum SortMode {
    NAME("Имя", "По названию предмета"),
    ID("ID", "По ID: minecraft:..."),
    COUNT("Кол-во", "Сначала большие стаки"),
    NBT("NBT", "По предмету, затем по NBT (компонентам)"),
    RARITY("Редк.", "Сначала редкие");

    public final String label;
    public final String hint;

    SortMode(String label, String hint) {
        this.label = label;
        this.hint = hint;
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("invsorter.txt");
    public static SortMode current = load();

    public static void next() {
        current = values()[(current.ordinal() + 1) % values().length];
        try {
            Files.writeString(FILE, current.name());
        } catch (IOException ignored) {
            // the setting simply won't survive a restart
        }
    }

    private static SortMode load() {
        try {
            return valueOf(Files.readString(FILE).trim());
        } catch (IOException | IllegalArgumentException e) {
            return NAME;
        }
    }

    Comparator<ItemStack> comparator() {
        Comparator<ItemStack> name = Comparator.comparing(s -> s.getHoverName().getString(), String.CASE_INSENSITIVE_ORDER);
        Comparator<ItemStack> id = Comparator.comparing(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        Comparator<ItemStack> data = Comparator.comparing(s -> s.getComponentsPatch().toString());
        Comparator<ItemStack> bigFirst = (a, b) -> Integer.compare(b.getCount(), a.getCount());

        Comparator<ItemStack> main = switch (this) {
            case NAME -> name;
            case ID, NBT -> id;
            case COUNT -> bigFirst;
            case RARITY -> (a, b) -> b.getRarity().compareTo(a.getRarity());
        };
        // identical stacks must end up together, full ones first
        return main.thenComparing(id).thenComparing(data).thenComparing(bigFirst);
    }
}
