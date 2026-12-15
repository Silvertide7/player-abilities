package net.silvertide.player_abilities.api.event;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.Ability;

public class AbilityLevelChangedEvent extends AbilityEvent {
    private final int oldLevel;

    public AbilityLevelChangedEvent(ServerPlayer player, Ability ability, int oldLevel, int newLevel) {
        super(player, ability, newLevel);
        this.oldLevel = oldLevel;
    }

    public int getOldLevel() {
        return oldLevel;
    }

    public int getNewLevel() {
        return getLevel();
    }
}
