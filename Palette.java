package com.cizim;

public final class Palette {
    private Palette() {}

    public static final int W = 96;
    public static final int H = 72;
    public static final int EMPTY = 21;

    // Ekran görüntüsündeki sıra: 7 satır x 3 sütun
    public static final int[] COLORS = {
            0xFF000000, 0xFF555555, 0xFFAAAAAA,
            0xFFFFFFFF, 0xFF7A1A1A, 0xFFD62E2E,
            0xFFFF8C1A, 0xFFFFD92E, 0xFF2E7A2E,
            0xFF4CC24C, 0xFFB2F04C, 0xFF1A2E8C,
            0xFF2E66F0, 0xFF66C8FF, 0xFF2E9E9E,
            0xFF6A1AB0, 0xFFD94CD0, 0xFFF5A8C8,
            0xFF5A3A1A, 0xFFB88850, 0xFFF5D8B0
    };

    public static final String[] WOOL = {
            "black_wool", "gray_wool", "light_gray_wool",
            "white_wool", "red_wool", "red_wool",
            "orange_wool", "yellow_wool", "green_wool",
            "green_wool", "lime_wool", "blue_wool",
            "blue_wool", "light_blue_wool", "cyan_wool",
            "purple_wool", "magenta_wool", "pink_wool",
            "brown_wool", "brown_wool", "pink_wool"
    };

    public static final String[] BLOCKS = {
            "black_concrete", "gray_concrete", "light_gray_concrete",
            "white_concrete", "red_terracotta", "red_concrete",
            "orange_concrete", "yellow_concrete", "green_concrete",
            "green_concrete_powder", "lime_concrete", "blue_concrete",
            "blue_concrete_powder", "light_blue_concrete", "cyan_concrete",
            "purple_concrete", "magenta_concrete", "pink_concrete",
            "brown_concrete", "brown_concrete_powder", "white_terracotta"
    };
}
