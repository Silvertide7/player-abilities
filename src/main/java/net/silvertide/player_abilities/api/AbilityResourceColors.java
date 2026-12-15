package net.silvertide.player_abilities.api;

public record AbilityResourceColors(int frameArgb, int fillArgb, int fillAtMaxArgb) {
    public AbilityResourceColors {
        requireVisibleAlpha("frameArgb", frameArgb);
        requireVisibleAlpha("fillArgb", fillArgb);
        requireVisibleAlpha("fillAtMaxArgb", fillAtMaxArgb);
    }

    static void requireVisibleAlpha(String colorName, int colorArgb) {
        if (colorArgb >>> 24 == 0) {
            throw new IllegalArgumentException(String.format(
                    "%s 0x%08X has alpha 0 and would be invisible; resource colours are ARGB, e.g. 0xFF%06X",
                    colorName, colorArgb, colorArgb & 0xFFFFFF));
        }
    }
}
