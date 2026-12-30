package com.example.helpers;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** All settings of all modules. The first option of every module is its on/off switch. */
public enum Settings {
    FINDER("finder", "Поиск по сундукам", 1, "выкл", "вкл"),
    FINDER_TIME("finder", "Показывать, сек", 2, "5", "10", "15", "30"),
    FINDER_RADIUS("finder", "Радиус, чанков", 2, "2", "4", "8"),
    FINDER_DOT("finder", "Точка на сундуке", 1, "нет", "да"),
    FINDER_DISTANCE("finder", "Расстояние в подписи", 1, "нет", "да"),
    FINDER_COLOR("finder", "Цвет точки", 0, "зелёный", "жёлтый", "голубой", "белый"),

    SORT("sort", "Сортировка", 1, "выкл", "вкл"),
    SORT_BUTTONS("sort", "Кнопки в окнах", 1, "нет", "да"),
    SORT_HOTBAR("sort", "Сортировать хотбар", 0, "нет", "да"),

    MOVE("move", "Быстрое перемещение", 1, "выкл", "вкл"),
    MOVE_SAME("move", "Что переносить", 0, "всё", "как первый"),

    MULTI("multi", "MultiMine", 1, "выкл", "вкл"),

    SCANNER("scanner", "Сканер руд", 1, "выкл", "вкл"),
    SCANNER_FUEL("scanner", "Расход топлива", 1, "нет", "да"),
    SCANNER_COOLDOWN("scanner", "Перезарядка, %", 2, "0", "50", "100", "150"),
    SCANNER_ALPHA("scanner", "Яркость контуров, %", 2, "40", "70", "100"),

    LIGHT("light", "Разметка света", 1, "выкл", "вкл"),
    LIGHT_RADIUS("light", "Радиус, блоков", 1, "8", "12", "16"),
    LIGHT_MARKS("light", "Максимум меток", 1, "75", "150", "300"),
    LIGHT_CROSS("light", "Крестики ближе, блоков", 1, "4", "6", "10"),
    LIGHT_YELLOW("light", "Жёлтые метки", 1, "нет", "да"),

    ZOOM("zoom", "Зум", 1, "выкл", "вкл"),
    ZOOM_LEVEL("zoom", "Приближение, раз", 2, "2", "3", "4", "6"),
    ZOOM_SMOOTH("zoom", "Плавность", 1, "нет", "да"),
    ZOOM_SENS("zoom", "Чувствительность мыши, %", 1, "25", "40", "60", "100"),

    WAYPOINTS("waypoints", "Метки", 1, "выкл", "вкл"),
    WAYPOINTS_DISTANCE("waypoints", "Расстояние в подписи", 1, "нет", "да"),
    WAYPOINTS_SIZE("waypoints", "Размер текста", 1, "большой", "средний", "маленький"),
    WAYPOINTS_RANGE("waypoints", "Скрывать дальше, блоков", 1, "500", "1000", "2000", "5000"),
    WAYPOINTS_DEATH("waypoints", "Метка смерти", 1, "нет", "да"),
    WAYPOINTS_DEATH_TP("waypoints", "Телепорт к месту смерти", 0, "нет", "да"),
    WAYPOINTS_TP("waypoints", "Телепорт (одиночка)", 1, "нет", "да"),
    WAYPOINTS_COST("waypoints", "Телепорт стоит опыта", 1, "нет", "да"),
    WAYPOINTS_COOLDOWN("waypoints", "Перезарядка телепорта, сек", 2, "0", "30", "60", "180"),

    INFO("info", "Инфо о блоке", 1, "выкл", "вкл"),
    INFO_SNEAK("info", "Только при приседании", 0, "нет", "да"),
    INFO_HARDNESS("info", "Прочность", 1, "нет", "да"),
    INFO_BLAST("info", "Защита от взрыва", 1, "нет", "да"),
    INFO_SIZE("info", "Размер панели", 0, "большой", "средний", "маленький"),
    INFO_ITEMS("info", "Предметы на земле", 1, "нет", "да"),

    HARVEST("harvest", "Умный урожай", 1, "выкл", "вкл"),
    HARVEST_HUNGER("harvest", "Расход сытости", 1, "нет", "да"),
    HARVEST_HOE("harvest", "Только с мотыгой в руке", 0, "нет", "да"),

    BRIDGE("bridge", "Мостостроение", 1, "выкл", "вкл"),
    BRIDGE_ANGLE("bridge", "Смотреть вниз минимум, градусов", 1, "15", "30", "45"),
    INFO_ICON("info", "Иконка", 1, "нет", "да"),
    INFO_MOD("info", "Название мода", 1, "нет", "да"),
    INFO_MOBS("info", "Показывать мобов", 1, "нет", "да");

    public final String module;
    public final String title;
    public final String[] choices;
    private final int def;
    private int value;

    Settings(String module, String title, int def, String... choices) {
        this.module = module;
        this.title = title;
        this.def = def;
        this.value = def;
        this.choices = choices;
    }

    public int index() {
        return value;
    }

    public boolean on() {
        return value == 1;
    }

    /** The chosen text as a number. */
    public int number() {
        return Integer.parseInt(choices[value]);
    }

    public void next() {
        value = (value + 1) % choices.length;
        save();
    }

    public static void reset(String module) {
        for (Settings s : values()) if (s.module.equals(module)) s.value = s.def;
        save();
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("helpers.properties");
    }

    private static void save() {
        Properties p = new Properties();
        for (Settings s : values()) p.setProperty(s.name(), "" + s.value);
        try (Writer w = Files.newBufferedWriter(file())) {
            p.store(w, "Helpers");
        } catch (IOException ignored) {
            // settings just won't survive a restart
        }
    }

    static {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(FabricLoader.getInstance().getConfigDir().resolve("helpers.properties"))) {
            p.load(r);
            for (Settings s : values()) {
                s.value = Math.floorMod(Integer.parseInt(p.getProperty(s.name(), "" + s.def)), s.choices.length);
            }
        } catch (IOException | NumberFormatException ignored) {
            // first start: defaults
        }
    }
}
