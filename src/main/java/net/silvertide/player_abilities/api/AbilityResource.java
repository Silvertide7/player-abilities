package net.silvertide.player_abilities.api;

import java.util.Objects;

public record AbilityResource(int maxValue, int holdTicks, int decayIntervalTicks, AbilityResourceColors colors) {
    public AbilityResource {
        if (maxValue < 1) {
            throw new IllegalArgumentException("Ability resource maxValue must be at least 1, got " + maxValue);
        }
        if (holdTicks < 0 || decayIntervalTicks < 0) {
            throw new IllegalArgumentException("Ability resource holdTicks and decayIntervalTicks cannot be negative");
        }
        Objects.requireNonNull(colors, "colors");
    }
}
