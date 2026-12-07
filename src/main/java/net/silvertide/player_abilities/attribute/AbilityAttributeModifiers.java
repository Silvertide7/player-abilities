package net.silvertide.player_abilities.attribute;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.silvertide.player_abilities.api.Ability;

public final class AbilityAttributeModifiers {
    private AbilityAttributeModifiers() {
    }

    public static void removeAll(ServerPlayer player, Ability ability, String modifierKind) {
        BuiltInRegistries.ATTRIBUTE.holders().forEach(attribute -> {
            for (AttributeModifier.Operation operation : AttributeModifier.Operation.values()) {
                removeIfPresent(player, attribute, modifierId(ability, modifierKind, attribute, operation));
            }
        });
    }

    public static void removeIfPresent(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation modifierId) {
        if (player.getAttributes().hasModifier(attribute, modifierId)) {
            player.getAttribute(attribute).removeModifier(modifierId);
        }
    }

    public static ResourceLocation modifierId(Ability ability, String modifierKind, Holder<Attribute> attribute,
                                              AttributeModifier.Operation operation) {
        ResourceLocation abilityId = ability.getId();
        ResourceLocation attributeId = attribute.unwrapKey().orElseThrow().location();
        return ResourceLocation.fromNamespaceAndPath(abilityId.getNamespace(),
                modifierKind + "/" + abilityId.getPath() + "/" + attributeId.getNamespace() + "." + attributeId.getPath()
                        + "/" + operation.getSerializedName());
    }
}
