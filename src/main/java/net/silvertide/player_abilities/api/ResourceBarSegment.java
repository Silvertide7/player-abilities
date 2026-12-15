package net.silvertide.player_abilities.api;

public record ResourceBarSegment(int colorArgb, int amount) {
    public static final int MOST_SEGMENTS_PER_BAR = 16;

    public ResourceBarSegment {
        AbilityResourceColors.requireVisibleAlpha("colorArgb", colorArgb);
    }
}
