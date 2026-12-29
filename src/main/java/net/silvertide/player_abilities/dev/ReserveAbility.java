package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;

import java.util.List;
import java.util.Optional;

public final class ReserveAbility extends PassiveAbility {
    static final int MAX_VALUE = 5;
    static final int MAX_VALUE_GAINED_FROM_EXPANSION = 5;
    static final double ARMOR_TOUGHNESS_WHILE_FULL = 1.0;
    private static final AbilityResource RESERVE = AbilityResource.keptWithoutDecay(MAX_VALUE,
            new AbilityResourceColors(0xFF2A1238, 0xFFA050E0, 0xFFE0B0FF), AbilityResourcePersistence.LOGOUT);
    private static final List<ResourceAttributeGrant> TOUGHNESS_WHILE_FULL = List.of(ResourceAttributeGrant.atThreshold(
            Attributes.ARMOR_TOUGHNESS, AttributeModifier.Operation.ADD_VALUE, AbilityResourceAmount.FULL,
            ARMOR_TOUGHNESS_WHILE_FULL));

    private final PassiveAbility expansion;

    public ReserveAbility(PassiveAbility expansion) {
        this.expansion = expansion;
    }

    @Override
    public Optional<AbilityResource> getResource(int level) {
        return Optional.of(RESERVE);
    }

    @Override
    public int adjustResourceMaxValue(ServerPlayer player, int level, int resolvedMaxValue) {
        return AbilityAPI.getPassiveLevel(player, expansion) > 0 ? resolvedMaxValue + MAX_VALUE_GAINED_FROM_EXPANSION
                : resolvedMaxValue;
    }

    @Override
    public List<ResourceAttributeGrant> getResourceAttributeGrants(int level) {
        return TOUGHNESS_WHILE_FULL;
    }
}
