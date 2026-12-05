package net.silvertide.player_abilities.api;

import java.util.Objects;

public record AbilityResourceCost(Ability holder, AbilityResourceAmount required, AbilityResourceAmount consumed) {
    public AbilityResourceCost {
        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(required, "required");
        Objects.requireNonNull(consumed, "consumed");
    }
}
