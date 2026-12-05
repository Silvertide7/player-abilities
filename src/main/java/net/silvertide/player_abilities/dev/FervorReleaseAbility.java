package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

import java.util.Optional;

public final class FervorReleaseAbility extends ActiveAbility {
    private static final int COOLDOWN_TICKS = 40;
    private static final int MINIMUM_FERVOR = 20;
    private static final float HEALTH_PER_FERVOR_POINT = 0.1f;

    private final Ability fervor;

    public FervorReleaseAbility(Ability fervor) {
        this.fervor = fervor;
    }

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.INSTANT;
    }

    @Override
    public int getCooldownTicks(int level) {
        return COOLDOWN_TICKS;
    }

    @Override
    public Optional<AbilityResourceCost> getResourceCost(int level) {
        return Optional.of(new AbilityResourceCost(fervor, AbilityResourceAmount.flat(MINIMUM_FERVOR), AbilityResourceAmount.FULL));
    }

    @Override
    public void onUse(ServerPlayer player, int level) {
        player.heal(AbilityAPI.getResourceValue(player, fervor) * HEALTH_PER_FERVOR_POINT);
    }
}
