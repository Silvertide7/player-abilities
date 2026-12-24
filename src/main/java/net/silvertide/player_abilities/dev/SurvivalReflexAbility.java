package net.silvertide.player_abilities.dev;

import net.silvertide.player_abilities.api.AbilityTrigger;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.TriggeredAbility;

public final class SurvivalReflexAbility extends TriggeredAbility<Void> {
    private static final int COOLDOWN_TICKS = 100;

    @Override
    public boolean isDisabledInAdventureMode() {
        return true;
    }

    @Override
    public AbilityTrigger<Void> getTrigger() {
        return PlayerTriggers.JUMP;
    }

    @Override
    public int getCooldownTicks(int level) {
        return COOLDOWN_TICKS;
    }
}
