package net.silvertide.player_abilities.api;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.config.AbilityConfig;

import java.util.List;
import java.util.Optional;

public abstract class GatedAbility extends Ability {
    public abstract int getCooldownTicks(int level);

    public int adjustCooldownTicks(ServerPlayer player, int level, int resolvedTicks) {
        return resolvedTicks;
    }

    public int getMaxCharges(int level) {
        return 1;
    }

    public int adjustMaxCharges(ServerPlayer player, int level, int resolvedCharges) {
        return resolvedCharges;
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

    public int getManaCost(int level) {
        return 0;
    }

    public int getEffectDurationTicks(int level) {
        return 0;
    }

    public int adjustEffectDurationTicks(ServerPlayer player, int level, int resolvedTicks) {
        return resolvedTicks;
    }

    public List<EffectGrant> getEffectGrants(int level) {
        return List.of();
    }
}
