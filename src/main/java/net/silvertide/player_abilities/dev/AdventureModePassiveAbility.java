package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AttributeGrant;
import net.silvertide.player_abilities.api.PassiveAbility;

import java.util.List;
import java.util.Optional;

public final class AdventureModePassiveAbility extends PassiveAbility {
    static final double ARMOR_BONUS = 2.0;
    private static final ResourceLocation EXCLUSIVE_GROUP =
            ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "adventure_mode");
    private static final AbilityResource RESOURCE = new AbilityResource(10, 60, 10,
            new AbilityResourceColors(0xFF12303A, 0xFF30B0E0, 0xFF90E8FF));

    private final boolean disabledInAdventureMode;

    AdventureModePassiveAbility(boolean disabledInAdventureMode) {
        this.disabledInAdventureMode = disabledInAdventureMode;
    }

    @Override
    public boolean isDisabledInAdventureMode() {
        return disabledInAdventureMode;
    }

    @Override
    public Optional<ResourceLocation> getExclusiveGroup() {
        return Optional.of(EXCLUSIVE_GROUP);
    }

    @Override
    public Optional<AbilityResource> getResource(int level) {
        return Optional.of(RESOURCE);
    }

    @Override
    public List<AttributeGrant> getAttributeGrants(int level) {
        return List.of(new AttributeGrant(Attributes.ARMOR, ARMOR_BONUS, AttributeModifier.Operation.ADD_VALUE));
    }
}
