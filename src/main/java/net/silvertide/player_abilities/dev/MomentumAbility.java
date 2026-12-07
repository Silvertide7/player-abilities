package net.silvertide.player_abilities.dev;

import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;

import java.util.List;
import java.util.Optional;

public final class MomentumAbility extends PassiveAbility {
    private static final AbilityResource MOMENTUM = new AbilityResource(10, 60, 10,
            new AbilityResourceColors(0xFF12303A, 0xFF30B0E0, 0xFF90E8FF));
    private static final int SPEED_STARTS_AT_PIPS = 5;
    private static final double SPEED_BONUS_AT_THRESHOLD = 0.1;
    private static final double SPEED_BONUS_AT_FULL = 0.3;
    private static final double STEP_HEIGHT_BONUS_AT_FULL = 0.5;

    @Override
    public Optional<AbilityResource> getResource(int level) {
        return Optional.of(MOMENTUM);
    }

    @Override
    public List<ResourceAttributeGrant> getResourceAttributeGrants(int level) {
        return List.of(
                new ResourceAttributeGrant(Attributes.MOVEMENT_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE,
                        AbilityResourceAmount.flat(SPEED_STARTS_AT_PIPS), SPEED_BONUS_AT_THRESHOLD, SPEED_BONUS_AT_FULL),
                ResourceAttributeGrant.atThreshold(Attributes.STEP_HEIGHT, AttributeModifier.Operation.ADD_VALUE,
                        AbilityResourceAmount.FULL, STEP_HEIGHT_BONUS_AT_FULL));
    }
}
