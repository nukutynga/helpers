package com.example.multimine;

/** Every setting is a list of choices; the chosen index is what gets saved and sent. */
public enum Option {
    SHAPE("Форма", 0, "Жила", "Туннель 1x1", "Туннель 1x2", "Стенка 3x3", "Стенка 5x5", "Лестница"),
    LIMIT("Лимит блоков", 3, "8", "16", "32", "64", "128", "256"),
    MATCH("Жила: какие блоки", 1, "Только такие же", "Похожие", "Любые"),
    DIAGONAL("Жила: по диагонали", 1, "Нет", "Да"),
    LEAVES("Деревья: с листвой", 0, "Нет", "Да"),
    SHAPE_SAME("Фигуры: что ломать", 0, "Всё", "Только такое же"),
    TOOL("Нужный инструмент", 1, "Не важно", "Обязателен"),
    RESERVE("Беречь инструмент", 2, "Нет", "1", "10", "25"),
    HUNGER("Стоп при голоде", 1, "Нет", "3 ед.", "6 ед."),
    EXHAUST("Доп. расход сытости", 0, "Нет", "Да"),
    DROPS("Дроп к игроку", 1, "Нет", "Да"),
    MODE("Клавиша копания", 0, "Удерживать", "Переключать"),
    PREVIEW("Предпросмотр", 1, "Выкл", "Вкл"),
    COLOR("Цвет точек", 0, "Зелёный", "Жёлтый", "Голубой", "Красный", "Белый");

    public final String title;
    public final int def;
    public final String[] choices;

    Option(String title, int def, String... choices) {
        this.title = title;
        this.def = def;
        this.choices = choices;
    }
}
