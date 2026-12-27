package com.example.multimine;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;

public final class Config {
    private final int[] values = new int[Option.values().length];

    public Config() {
        reset();
    }

    public void reset() {
        for (Option o : Option.values()) values[o.ordinal()] = o.def;
    }

    public int get(Option o) {
        return values[o.ordinal()];
    }

    public boolean is(Option o, int index) {
        return get(o) == index;
    }

    public void set(Option o, int index) {
        values[o.ordinal()] = Math.floorMod(index, o.choices.length);
    }

    public int limit() {
        return Integer.parseInt(Option.LIMIT.choices[get(Option.LIMIT)]);
    }

    public Config copy() {
        Config c = new Config();
        System.arraycopy(values, 0, c.values, 0, values.length);
        return c;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Config c && Arrays.equals(values, c.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("multimine.properties");
    }

    public static Config load() {
        Config c = new Config();
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file())) {
            p.load(r);
            for (Option o : Option.values()) {
                c.set(o, Integer.parseInt(p.getProperty(o.name(), "" + o.def)));
            }
        } catch (IOException | NumberFormatException e) {
            c.reset();
        }
        return c;
    }

    public void save() {
        Properties p = new Properties();
        for (Option o : Option.values()) p.setProperty(o.name(), "" + get(o));
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "MultiMine");
        } catch (IOException ignored) {
            // settings just won't survive a restart
        }
    }
}
