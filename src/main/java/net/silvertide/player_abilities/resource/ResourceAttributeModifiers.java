package net.silvertide.player_abilities.resource;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;
import net.silvertide.player_abilities.attribute.AbilityAttributeModifiers;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityResourceState;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;

final class ResourceAttributeModifiers {
    private static final String RESOURCE_MODIFIER_KIND = "resource";
    private static final int NO_CONFIG_GENERATION_CACHED = -1;
    private static final Map<AbilityLevel, List<GrantWithModifierId>> GRANTS_BY_ABILITY_LEVEL = new HashMap<>();
    private static final Map<Ability, Set<Ability>> OTHER_READERS_BY_HOLDER = new HashMap<>();
    private static final Map<Ability, Set<Ability>> OTHER_HOLDERS_BY_READER = new HashMap<>();
    private static int cachedConfigGeneration = NO_CONFIG_GENERATION_CACHED;

    private record AbilityLevel(Ability ability, int level) {
    }

    private record GrantWithModifierId(ResourceAttributeGrant grant, Ability holder, ResourceLocation modifierId) {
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

    static Set<Ability> otherHoldersReadBy(Ability reader) {
        invalidateIfConfigChanged();
        return OTHER_HOLDERS_BY_READER.getOrDefault(reader, Set.of());
    }

    static void refresh(ServerPlayer player, Ability holder, AbilityResourceState state, int value, int maxValue) {
        Map<ResourceLocation, PendingModifier> activeById = new HashMap<>();
        addActiveModifiers(activeById, player, holder, holder, value, maxValue);
        invalidateIfConfigChanged();
        for (Ability reader : OTHER_READERS_BY_HOLDER.getOrDefault(holder, Set.of())) {
            addActiveModifiers(activeById, player, reader, holder, value, maxValue);
        }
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

    private static void addActiveModifiers(Map<ResourceLocation, PendingModifier> activeById, ServerPlayer player,
                                           Ability reader, Ability holder, int value, int maxValue) {
        int readerLevel = AbilityResources.activeLevel(player, reader);
        if (readerLevel == 0) {
            return;
        }
        for (GrantWithModifierId cached : cachedGrants(reader, readerLevel)) {
            ResourceAttributeGrant grant = cached.grant();
            if (cached.holder() != holder) {
                continue;
            }
            OptionalDouble amount = grant.resolveAmount(value, maxValue);
            AttributeInstance attributeInstance = amount.isPresent() ? player.getAttribute(grant.attribute()) : null;
            if (attributeInstance != null) {
                activeById.merge(cached.modifierId(), new PendingModifier(grant.attribute(), attributeInstance,
                        grant.operation(), amount.getAsDouble()), PendingModifier::combine);
            }
        }
    }

    private static List<GrantWithModifierId> cachedGrants(Ability ability, int level) {
        invalidateIfConfigChanged();
        return GRANTS_BY_ABILITY_LEVEL.computeIfAbsent(new AbilityLevel(ability, level), key ->
                AbilityConfigs.resourceAttributeGrants(ability, level).stream()
                        .filter(grant -> grant.attribute().unwrapKey().isPresent())
                        .map(grant -> withModifierId(ability, grant))
                        .toList());
    }

    private static GrantWithModifierId withModifierId(Ability declaringAbility, ResourceAttributeGrant grant) {
        Ability holder = grant.readsResourceOf(declaringAbility);
        String modifierKind = holder == declaringAbility ? RESOURCE_MODIFIER_KIND
                : RESOURCE_MODIFIER_KIND + "/" + holder.getId().getNamespace() + "/" + holder.getId().getPath();
        return new GrantWithModifierId(grant, holder,
                AbilityAttributeModifiers.modifierId(declaringAbility, modifierKind, grant.attribute(), grant.operation()));
    }

    private static void invalidateIfConfigChanged() {
        int configGeneration = AbilityConfigs.generation();
        if (cachedConfigGeneration != configGeneration) {
            cachedConfigGeneration = configGeneration;
            GRANTS_BY_ABILITY_LEVEL.clear();
            indexReadersOfOtherHolders();
        }
    }

    private static void indexReadersOfOtherHolders() {
        OTHER_READERS_BY_HOLDER.clear();
        OTHER_HOLDERS_BY_READER.clear();
        for (Ability reader : AbilityRegistry.ABILITIES) {
            try {
                indexOtherHoldersReadBy(reader);
            } catch (RuntimeException exception) {
                PlayerAbilities.LOGGER.error("Ability {} threw while indexing its resource attribute grants; skipping it",
                        reader.getId(), exception);
            }
        }
    }

    private static void indexOtherHoldersReadBy(Ability reader) {
        for (int level = AbilityAPI.MIN_LEVEL; level <= AbilityConfigs.maxLevel(reader); level++) {
            for (ResourceAttributeGrant grant : AbilityConfigs.resourceAttributeGrants(reader, level)) {
                Ability holder = grant.readsResourceOf(reader);
                if (holder != reader) {
                    OTHER_READERS_BY_HOLDER.computeIfAbsent(holder, key -> new LinkedHashSet<>()).add(reader);
                    OTHER_HOLDERS_BY_READER.computeIfAbsent(reader, key -> new LinkedHashSet<>()).add(holder);
                }
            }
        }
    }

    private static void setIfChanged(ResourceLocation modifierId, PendingModifier pending) {
        AttributeModifier existing = pending.attributeInstance().getModifier(modifierId);
        if (existing == null || existing.amount() != pending.summedAmount()) {
            pending.attributeInstance().addOrUpdateTransientModifier(
                    new AttributeModifier(modifierId, pending.summedAmount(), pending.operation()));
        }
    }
}
