package net.silvertide.player_abilities.dev;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;

import java.util.List;
import java.util.Optional;

public final class MomentumStrideAbility extends PassiveAbility {
    static final double SPEED_BONUS_AT_ONE_PIP = 0.02;
    static final double SPEED_BONUS_AT_FULL = 0.2;

    private final Ability momentum;

    MomentumStrideAbility(Ability momentum) {
        this.momentum = momentum;
    }

    @Override
    public List<ResourceAttributeGrant> getResourceAttributeGrants(int level) {
        return List.of(new ResourceAttributeGrant(Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                AbilityResourceAmount.flat(1), SPEED_BONUS_AT_ONE_PIP, SPEED_BONUS_AT_FULL, Optional.of(momentum)));
    }
}
