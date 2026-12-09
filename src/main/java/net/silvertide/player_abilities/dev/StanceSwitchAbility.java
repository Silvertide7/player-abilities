package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityTrigger;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.TriggeredAbility;

import java.util.function.Predicate;

public final class StanceSwitchAbility<T> extends TriggeredAbility<T> {
    static final float HALF_HEALTH = 0.5f;
    private static final int COOLDOWN_TICKS = 100;

    private final AbilityTrigger<T> trigger;
    private final Predicate<T> firesWhen;
    private final PassiveAbility stance;

    StanceSwitchAbility(AbilityTrigger<T> trigger, Predicate<T> firesWhen, PassiveAbility stance) {
        this.trigger = trigger;
        this.firesWhen = firesWhen;
        this.stance = stance;
    }

    @Override
    public AbilityTrigger<T> getTrigger() {
        return trigger;
    }

    @Override
    public boolean shouldTrigger(ServerPlayer player, int level, T context) {
        return firesWhen.test(context) && !AbilityAPI.isPassiveEnabled(player, stance);
    }

    @Override
    public int getCooldownTicks(int level) {
        return COOLDOWN_TICKS;
    }

    @Override
    public void onTrigger(ServerPlayer player, int level) {
        AbilityAPI.setPassiveEnabled(player, stance, true);
    }
}
