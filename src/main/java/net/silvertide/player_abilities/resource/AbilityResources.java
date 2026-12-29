package net.silvertide.player_abilities.resource;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.api.ResourceBarSegment;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.AbilityResourceState;
import net.silvertide.player_abilities.network.AbilitySync;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class AbilityResources {
    private AbilityResources() {
    }

    public static boolean canHold(Player player, Ability ability) {
        return configuredResource(ability, holderLevel(getData(player), ability)).isPresent();
    }

    public static int maxValue(Player player, Ability ability) {
        return maxValue(player, getData(player), ability);
    }

    public static boolean meetsCost(Player player, AbilityResourceCost cost) {
        if (cost.required().isNone()) {
            return true;
        }
        AbilityData abilityData = getData(player);
        int maxValue = maxValue(player, abilityData, cost.holder());
        return maxValue > 0 && abilityData.getResourceValue(cost.holder()) >= cost.required().resolve(maxValue);
    }

    public static void payCost(ServerPlayer player, AbilityResourceCost cost) {
        int maxValue = maxValue(player, getData(player), cost.holder());
        if (maxValue == 0) {
            return;
        }
        if (cost.consumed().isNone()) {
            showOnHud(player, cost.holder());
        } else {
            addValue(player, cost.holder(), -cost.consumed().resolve(maxValue));
        }
    }

    public static void showOnHud(ServerPlayer player, Ability ability) {
        AbilityData abilityData = getData(player);
        int level = holderLevel(abilityData, ability);
        boolean isKept = configuredResource(ability, level)
                .filter(resource -> resource.persistence().survivesLogout()).isPresent();
        if (!isKept) {
            return;
        }
        AbilityResourceState state = abilityData.getResourceState(ability);
        if (state == null) {
            AbilitySync.syncResourceShownEmpty(player, ability, level, maxValue(player, abilityData, ability));
        } else {
            AbilitySync.syncResource(player, ability, state);
        }
    }

    public static boolean setBarSegments(ServerPlayer player, Ability ability, List<ResourceBarSegment> segments) {
        AbilityResourceState state = getData(player).getResourceState(ability);
        if (state == null) {
            return false;
        }
        List<ResourceBarSegment> drawableSegments = segments.stream().filter(segment -> segment.amount() > 0)
                .limit(ResourceBarSegment.MOST_SEGMENTS_PER_BAR).toList();
        if (!drawableSegments.equals(state.getBarSegments())) {
            state.setBarSegments(drawableSegments);
            AbilitySync.syncResource(player, ability, state);
        }
        return true;
    }

    public static int setValue(ServerPlayer player, Ability ability, int value) {
        return changeValue(player, ability, value, false);
    }

    public static int addValue(ServerPlayer player, Ability ability, int amount) {
        return changeValue(player, ability, (long) getData(player).getResourceValue(ability) + amount, amount > 0);
    }

    public static void clear(ServerPlayer player, Ability ability) {
        clear(player, getData(player), ability);
    }

    public static void clearOrRefreshAfterSwitched(ServerPlayer player, Ability ability) {
        AbilityData abilityData = getData(player);
        int level = holderLevel(abilityData, ability);
        AbilityResourceState state = abilityData.getResourceState(ability);
        if (configuredResource(ability, level).isEmpty()) {
            clear(player, abilityData, ability);
        } else if (state != null) {
            ResourceAttributeModifiers.refresh(player, ability, state, state.getValue(), state.getMaxValue());
        }
    }

    public static void clearAllLostOnLogout(ServerPlayer player) {
        clearAllMatching(player, getData(player), persistence -> !persistence.survivesLogout());
    }

    public static void clearAllLostOnDeath(ServerPlayer player) {
        clearAllMatching(player, getData(player), persistence -> !persistence.survivesDeath());
    }

    public static void clearAllLostWhenPlayerIsReplaced(ServerPlayer replacedPlayer, ServerPlayer replacementPlayer,
                                                        boolean wasDeath) {
        Predicate<AbilityResourcePersistence> isLost = wasDeath
                ? persistence -> !persistence.survivesDeath()
                : persistence -> !persistence.survivesLogout();
        AbilityData replacementData = getData(replacementPlayer);
        for (Ability ability : heldAbilities(replacementData)) {
            if (isLost.test(persistenceOf(ability, replacementData.getResourceState(ability)))) {
                replacementData.removeResource(ability);
            }
        }
        clearAllMatching(replacementPlayer, getData(replacedPlayer), isLost);
    }

    public static void restoreKeptAfterLoad(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        for (Ability ability : heldAbilities(abilityData)) {
            AbilityResourceState state = abilityData.getResourceState(ability);
            if (state == null) {
                continue;
            }
            int level = holderLevel(abilityData, ability);
            int savedValue = state.getValue();
            Optional<AbilityResource> keptResource = configuredResource(player, ability, level)
                    .filter(resource -> resource.persistence().survivesLogout())
                    .map(resource -> withRoomForValueUntilTheNextResize(resource, savedValue));
            if (keptResource.isEmpty()) {
                clear(player, abilityData, ability);
                continue;
            }
            state.store(savedValue, level, keptResource.get());
            state.restartHold(keptResource.get());
            ResourceAttributeModifiers.refresh(player, ability, state, savedValue, keptResource.get().maxValue());
            notifyChanged(player, ability, level, 0, savedValue);
        }
        abilityData.markPlayerLimitsStale();
    }

    private static AbilityResource withRoomForValueUntilTheNextResize(AbilityResource resource, int value) {
        return value > resource.maxValue() ? resource.withMaxValue(value) : resource;
    }

    public static void reclampToLevel(ServerPlayer player, Ability ability, int level) {
        reclampToLevel(player, getData(player), ability, level);
    }

    public static void reclampAllToCurrentConfig(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        for (Ability ability : heldAbilities(abilityData)) {
            int level = holderLevel(abilityData, ability);
            reclampToLevel(player, abilityData, ability, level);
            AbilityResourceState state = abilityData.getResourceState(ability);
            if (state != null && configuredResource(ability, level).isPresent()) {
                ResourceAttributeModifiers.refresh(player, ability, state, state.getValue(), state.getMaxValue());
            }
        }
    }

    public static List<Ability> holdersWhosePlayerMaxValueChanged(ServerPlayer player, AbilityData abilityData) {
        if (abilityData.getResourcesOldestGainFirst().isEmpty()) {
            return List.of();
        }
        return heldAbilities(abilityData).stream().filter(ability -> {
            int playerMaxValue = maxValue(player, abilityData, ability);
            AbilityResourceState state = abilityData.getResourceState(ability);
            return state != null && playerMaxValue > 0 && playerMaxValue != state.getMaxValue();
        }).toList();
    }

    public static void resizeToPlayerMaxValue(ServerPlayer player, AbilityData abilityData, List<Ability> holders) {
        for (Ability ability : holders) {
            AbilityResourceState state = abilityData.getResourceState(ability);
            int level = holderLevel(abilityData, ability);
            Optional<AbilityResource> resource = configuredResource(player, ability, level);
            if (state != null && resource.isPresent()) {
                storeValue(player, abilityData, ability, level, resource.get(),
                        clampToMaxValue(resource.get(), state.getValue()), false);
            }
        }
    }

    public static void refreshGrantsReadingOtherResources(ServerPlayer player, Ability reader) {
        AbilityData abilityData = getData(player);
        for (Ability holder : ResourceAttributeModifiers.otherHoldersReadBy(reader)) {
            AbilityResourceState state = abilityData.getResourceState(holder);
            if (state != null && configuredResource(holder, holderLevel(abilityData, holder)).isPresent()) {
                ResourceAttributeModifiers.refresh(player, holder, state, state.getValue(), state.getMaxValue());
            }
        }
    }

    public static void tickDecay(ServerPlayer player, AbilityData abilityData) {
        if (abilityData.getResourcesOldestGainFirst().isEmpty()) {
            return;
        }
        List<Map.Entry<Ability, AbilityResourceState>> resourcesWithPointDue = null;
        for (Map.Entry<Ability, AbilityResourceState> entry : abilityData.getResourcesOldestGainFirst().entrySet()) {
            if (entry.getValue().tickDecayAndReportPointDue()) {
                if (resourcesWithPointDue == null) {
                    resourcesWithPointDue = new ArrayList<>();
                }
                resourcesWithPointDue.add(Map.entry(entry.getKey(), entry.getValue()));
            }
        }
        if (resourcesWithPointDue == null) {
            return;
        }
        for (Map.Entry<Ability, AbilityResourceState> due : resourcesWithPointDue) {
            if (abilityData.getResourceState(due.getKey()) == due.getValue()) {
                loseDecayedPoint(player, abilityData, due.getKey(), due.getValue().getValue());
            }
        }
    }

    private static int changeValue(ServerPlayer player, Ability ability, long requestedValue, boolean isGain) {
        AbilityData abilityData = getData(player);
        int level = holderLevel(abilityData, ability);
        Optional<AbilityResource> resource = configuredResource(player, ability, level);
        if (resource.isEmpty()) {
            return 0;
        }
        int oldValue = abilityData.getResourceValue(ability);
        boolean isAwaitingAResizeToASmallerMaxValue = oldValue > resource.get().maxValue();
        if (isGain && isAwaitingAResizeToASmallerMaxValue) {
            return oldValue;
        }
        int newValue = clampToMaxValue(resource.get(), requestedValue);
        boolean restartsHold = newValue > oldValue || (isGain && newValue > 0);
        if (newValue != oldValue || restartsHold) {
            storeValue(player, abilityData, ability, level, resource.get(), newValue, restartsHold);
        }
        return abilityData.getResourceValue(ability);
    }

    private static void reclampToLevel(ServerPlayer player, AbilityData abilityData, Ability ability, int level) {
        int currentValue = abilityData.getResourceValue(ability);
        if (currentValue == 0) {
            return;
        }
        Optional<AbilityResource> resource = configuredResource(player, ability, level);
        if (resource.isEmpty()) {
            clear(player, abilityData, ability);
        } else {
            storeValue(player, abilityData, ability, level, resource.get(),
                    clampToMaxValue(resource.get(), currentValue), false);
        }
    }

    private static void clearAllMatching(ServerPlayer player, AbilityData abilityData,
                                         Predicate<AbilityResourcePersistence> shouldClear) {
        for (Ability ability : heldAbilities(abilityData)) {
            AbilityResourceState state = abilityData.getResourceState(ability);
            if (state != null && shouldClear.test(persistenceOf(ability, state))) {
                clear(player, abilityData, ability);
            }
        }
    }

    private static AbilityResourcePersistence persistenceOf(Ability ability, AbilityResourceState state) {
        return AbilityConfigs.resourcePersistence(ability, state.getLevel());
    }

    private static void clear(ServerPlayer player, AbilityData abilityData, Ability ability) {
        AbilityResourceState state = abilityData.getResourceState(ability);
        if (state == null) {
            return;
        }
        abilityData.removeResource(ability);
        AbilitySync.syncResourceCleared(player, ability);
        ResourceAttributeModifiers.removeAll(player, state);
        notifyChanged(player, ability, state.getLevel(), state.getValue(), 0);
    }

    private static void storeValue(ServerPlayer player, AbilityData abilityData, Ability ability, int level,
                                   AbilityResource resource, int newValue, boolean restartsHold) {
        if (newValue == 0) {
            clear(player, abilityData, ability);
            return;
        }
        int oldValue = abilityData.getResourceValue(ability);
        AbilityResourceState state = newValue > oldValue ? abilityData.getOrCreateResourceAsNewestGain(ability)
                : abilityData.getResourceState(ability);
        boolean levelChanged = oldValue > 0 && state.getLevel() != level;
        boolean maxValueChanged = state.getMaxValue() != resource.maxValue();
        state.store(newValue, level, resource);
        if (restartsHold) {
            state.restartHold(resource);
        }
        AbilitySync.syncResource(player, ability, state);
        if (newValue != oldValue || levelChanged || maxValueChanged) {
            ResourceAttributeModifiers.refresh(player, ability, state, newValue, resource.maxValue());
        }
        if (newValue != oldValue || levelChanged) {
            notifyChanged(player, ability, level, oldValue, newValue);
        }
    }

    private static void notifyChanged(ServerPlayer player, Ability ability, int level, int oldValue, int newValue) {
        try {
            ability.onResourceChanged(player, level, oldValue, newValue);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in onResourceChanged; skipping it", ability.getId(), exception);
        }
    }

    private static void loseDecayedPoint(ServerPlayer player, AbilityData abilityData, Ability ability, int currentValue) {
        int level = holderLevel(abilityData, ability);
        Optional<AbilityResource> resource = configuredResource(player, ability, level);
        if (resource.isEmpty()) {
            clear(player, abilityData, ability);
        } else {
            storeValue(player, abilityData, ability, level, resource.get(),
                    clampToMaxValue(resource.get(), currentValue - 1L), false);
        }
    }

    static int activeLevel(Player player, Ability ability) {
        AbilityData abilityData = getData(player);
        return abilityData.isSwitchedOff(ability) ? 0 : abilityData.getEffectiveLevel(ability);
    }

    private static int holderLevel(AbilityData abilityData, Ability ability) {
        int level = abilityData.getEffectiveLevel(ability);
        if (level == 0 || !abilityData.isSwitchedOff(ability)) {
            return level;
        }
        return AbilityConfigs.resourcePersistence(ability, level).survivesLogout() ? level : 0;
    }

    private static int maxValue(Player player, AbilityData abilityData, Ability ability) {
        int level = holderLevel(abilityData, ability);
        Optional<AbilityResource> resource = configuredResource(ability, level);
        if (resource.isEmpty()) {
            return 0;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            return AbilityConfigs.resourceMaxValue(serverPlayer, ability, level, resource.get());
        }
        AbilityResourceState stateSyncedFromServer = abilityData.getResourceState(ability);
        return stateSyncedFromServer == null ? resource.get().maxValue() : stateSyncedFromServer.getMaxValue();
    }

    private static Optional<AbilityResource> configuredResource(Ability ability, int level) {
        return level == 0 ? Optional.empty() : AbilityConfigs.resource(ability, level);
    }

    private static Optional<AbilityResource> configuredResource(ServerPlayer player, Ability ability, int level) {
        return level == 0 ? Optional.empty() : AbilityConfigs.resource(player, ability, level);
    }

    private static int clampToMaxValue(AbilityResource resource, long value) {
        return (int) Mth.clamp(value, 0, resource.maxValue());
    }

    private static List<Ability> heldAbilities(AbilityData abilityData) {
        return List.copyOf(abilityData.getResourcesOldestGainFirst().keySet());
    }

    private static AbilityData getData(Player player) {
        return player.getData(AbilityAttachments.ABILITY_DATA);
    }
}
