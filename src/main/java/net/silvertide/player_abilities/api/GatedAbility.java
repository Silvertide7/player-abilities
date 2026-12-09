package net.silvertide.player_abilities.api;

import net.silvertide.player_abilities.config.AbilityConfig;

import java.util.List;
import java.util.Optional;

public abstract class GatedAbility extends Ability {
    public abstract int getCooldownTicks(int level);

    public int getMaxCharges(int level) {
        return 1;
    }

    public int getKillRequirement(int level) {
        return 0;
    }

    public float getDamageTakenRequirement(int level) {
        return 0;
    }

    public Optional<AbilityConfig.PmmoUseRequirement> getDefaultPmmoUseRequirement() {
        return Optional.empty();
    }

    public Optional<AbilityResourceCost> getResourceCost(int level) {
        return Optional.empty();
    }

    public int getEffectDurationTicks(int level) {
        return 0;
    }

    public List<EffectGrant> getEffectGrants(int level) {
        return List.of();
    }
}
