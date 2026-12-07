package net.silvertide.player_abilities.resource;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;
import net.silvertide.player_abilities.attribute.AbilityAttributeModifiers;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityResourceState;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

final class ResourceAttributeModifiers {
    private static final String RESOURCE_MODIFIER_KIND = "resource";
    private static final int NO_CONFIG_GENERATION_CACHED = -1;
    private static final Map<AbilityLevel, List<GrantWithModifierId>> GRANTS_BY_ABILITY_LEVEL = new HashMap<>();
    private static int cachedConfigGeneration = NO_CONFIG_GENERATION_CACHED;

    private record AbilityLevel(Ability ability, int level) {
    }

    private record GrantWithModifierId(ResourceAttributeGrant grant, ResourceLocation modifierId) {
    }

    private record PendingModifier(Holder<Attribute> attribute, AttributeInstance attributeInstance,
                                   AttributeModifier.Operation operation, double summedAmount) {
        PendingModifier combine(PendingModifier other) {
            return new PendingModifier(attribute, attributeInstance, operation, summedAmount + other.summedAmount);
        }
    }

    private ResourceAttributeModifiers() {
    }

    static void removeAll(ServerPlayer player, AbilityResourceState state) {
        state.getAppliedAttributeModifiers().forEach((modifierId, attribute) ->
                AbilityAttributeModifiers.removeIfPresent(player, attribute, modifierId));
        state.getAppliedAttributeModifiers().clear();
    }

    static void refresh(ServerPlayer player, Ability ability, AbilityResourceState state, int level, int value, int maxValue) {
        Map<ResourceLocation, PendingModifier> activeById = activeModifiers(player, ability, level, value, maxValue);
        Map<ResourceLocation, Holder<Attribute>> applied = state.getAppliedAttributeModifiers();
        applied.entrySet().removeIf(entry -> {
            if (activeById.containsKey(entry.getKey())) {
                return false;
            }
            AbilityAttributeModifiers.removeIfPresent(player, entry.getValue(), entry.getKey());
            return true;
        });
        activeById.forEach((modifierId, pending) -> {
            setIfChanged(modifierId, pending);
            applied.put(modifierId, pending.attribute());
        });
    }

    private static Map<ResourceLocation, PendingModifier> activeModifiers(ServerPlayer player, Ability ability, int level,
                                                                         int value, int maxValue) {
        Map<ResourceLocation, PendingModifier> activeById = new HashMap<>();
        for (GrantWithModifierId cached : cachedGrants(ability, level)) {
            ResourceAttributeGrant grant = cached.grant();
            OptionalDouble amount = grant.resolveAmount(value, maxValue);
            AttributeInstance attributeInstance = amount.isPresent() ? player.getAttribute(grant.attribute()) : null;
            if (attributeInstance != null) {
                activeById.merge(cached.modifierId(), new PendingModifier(grant.attribute(), attributeInstance,
                        grant.operation(), amount.getAsDouble()), PendingModifier::combine);
            }
        }
        return activeById;
    }

    private static List<GrantWithModifierId> cachedGrants(Ability ability, int level) {
        int configGeneration = AbilityConfigs.generation();
        if (cachedConfigGeneration != configGeneration) {
            GRANTS_BY_ABILITY_LEVEL.clear();
            cachedConfigGeneration = configGeneration;
        }
        return GRANTS_BY_ABILITY_LEVEL.computeIfAbsent(new AbilityLevel(ability, level), key ->
                AbilityConfigs.resourceAttributeGrants(ability, level).stream()
                        .filter(grant -> grant.attribute().unwrapKey().isPresent())
                        .map(grant -> new GrantWithModifierId(grant, AbilityAttributeModifiers.modifierId(
                                ability, RESOURCE_MODIFIER_KIND, grant.attribute(), grant.operation())))
                        .toList());
    }

    private static void setIfChanged(ResourceLocation modifierId, PendingModifier pending) {
        AttributeModifier existing = pending.attributeInstance().getModifier(modifierId);
        if (existing == null || existing.amount() != pending.summedAmount()) {
            pending.attributeInstance().addOrUpdateTransientModifier(
                    new AttributeModifier(modifierId, pending.summedAmount(), pending.operation()));
        }
    }
}
