package net.silvertide.player_abilities.dev;

import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

public final class SurvivalFocusAbility extends ActiveAbility {
    private static final int USE_TICKS = 20;
    private static final int COOLDOWN_TICKS = 100;
    private static final int EFFECT_DURATION_TICKS = 200;

    @Override
    public boolean isDisabledInAdventureMode() {
        return true;
    }

    @Override
    public boolean isDisabledInProtectedStructures() {
        return true;
    }

    @Override
    public AbilityUseType getUseType() {
        return AbilityUseType.CHARGED;
    }

    @Override
    public int getUseTicks(int level) {
        return USE_TICKS;
    }

    @Override
    public int getCooldownTicks(int level) {
        return COOLDOWN_TICKS;
    }

    @Override
    public int getEffectDurationTicks(int level) {
        return EFFECT_DURATION_TICKS;
    }
}
