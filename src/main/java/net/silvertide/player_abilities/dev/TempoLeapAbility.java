package net.silvertide.player_abilities.dev;

import net.minecraft.world.effect.MobEffects;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AbilityTrigger;
import net.silvertide.player_abilities.api.EffectGrant;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.TriggeredAbility;

import java.util.List;
import java.util.Optional;

public final class TempoLeapAbility extends TriggeredAbility<Void> {
    private static final int COOLDOWN_TICKS = 20;
    private static final int JUMP_BOOST_DURATION_TICKS = 100;

    private final Ability tempo;

    public TempoLeapAbility(Ability tempo) {
        this.tempo = tempo;
    }

    @Override
    public AbilityTrigger<Void> getTrigger() {
        return PlayerTriggers.JUMP;
    }

    @Override
    public int getCooldownTicks(int level) {
        return COOLDOWN_TICKS;
    }

    @Override
    public Optional<AbilityResourceCost> getResourceCost(int level) {
        return Optional.of(new AbilityResourceCost(tempo, AbilityResourceAmount.FULL, AbilityResourceAmount.HALF));
    }

    @Override
    public List<EffectGrant> getEffectGrants(int level) {
        return List.of(new EffectGrant(MobEffects.JUMP, JUMP_BOOST_DURATION_TICKS, 1));
    }
}
