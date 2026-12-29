package net.silvertide.player_abilities.api;

import java.util.Objects;

public record AbilityResource(int maxValue, int holdTicks, int decayIntervalTicks, AbilityResourceColors colors,
                              AbilityResourcePersistence persistence) {
    public AbilityResource {
        if (maxValue < 1) {
            throw new IllegalArgumentException("Ability resource maxValue must be at least 1, got " + maxValue);
        }
        if (holdTicks < 0 || decayIntervalTicks < 0) {
            throw new IllegalArgumentException("Ability resource holdTicks and decayIntervalTicks cannot be negative");
        }
        Objects.requireNonNull(colors, "colors");
        Objects.requireNonNull(persistence, "persistence");
    }

    public AbilityResource(int maxValue, int holdTicks, int decayIntervalTicks, AbilityResourceColors colors) {
        this(maxValue, holdTicks, decayIntervalTicks, colors, AbilityResourcePersistence.NONE);
    }

    public static AbilityResource keptWithoutDecay(int maxValue, AbilityResourceColors colors,
                                                   AbilityResourcePersistence persistence) {
        return new AbilityResource(maxValue, 0, 0, colors, persistence);
    }

    public AbilityResource withMaxValue(int newMaxValue) {
        return new AbilityResource(newMaxValue, holdTicks, decayIntervalTicks, colors, persistence);
    }

    public AbilityResource withHoldTicks(int newHoldTicks) {
        return new AbilityResource(maxValue, newHoldTicks, decayIntervalTicks, colors, persistence);
    }
}
