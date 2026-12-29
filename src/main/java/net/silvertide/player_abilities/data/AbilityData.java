package net.silvertide.player_abilities.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.ResourceBarSegment;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.Cooldown;
import net.silvertide.player_abilities.api.GatedAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.TriggeredAbility;
import net.silvertide.player_abilities.config.AbilityConfigs;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedMap;
import java.util.Set;
import java.util.stream.Collectors;

public class AbilityData {
    public static final ResourceLocation CLIENT_SYNCED_SOURCE = PlayerAbilities.id("client_synced");
    public static final int MAX_PINNED_ABILITIES = 9;

    public static final Codec<AbilityData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT))
                    .optionalFieldOf("leveled_grants", Map.of())
                    .forGetter(AbilityData::grantsAsIds),
            Codec.unboundedMap(ResourceLocation.CODEC, Cooldown.CODEC)
                    .optionalFieldOf("cooldowns", Map.of())
                    .forGetter(AbilityData::cooldownsAsIds),
            Codec.unboundedMap(ResourceLocation.CODEC, ActiveEffect.CODEC)
                    .optionalFieldOf("effects", Map.of())
                    .forGetter(AbilityData::effectsAsIds),
            Codec.unboundedMap(ResourceLocation.CODEC, RequirementProgress.CODEC)
                    .optionalFieldOf("requirements", Map.of())
                    .forGetter(AbilityData::requirementsAsIds),
            ResourceLocation.CODEC.listOf().optionalFieldOf("disabled_passives", List.of())
                    .forGetter(AbilityData::disabledPassivesAsIds),
            ResourceLocation.CODEC.optionalFieldOf("selected")
                    .forGetter(abilityData -> abilityData.getSelected().map(Ability::getId)),
            ResourceLocation.CODEC.listOf().optionalFieldOf("pinned", List.of())
                    .forGetter(abilityData -> abilityData.pinned.stream().map(Ability::getId).toList()),
            Codec.unboundedMap(ResourceLocation.CODEC, AbilityResourceState.SavedResource.CODEC)
                    .lenientOptionalFieldOf("kept_resources", Map.of())
                    .forGetter(AbilityData::keptResourcesAsIds)
    ).apply(instance, AbilityData::fromSerialized));

    public record TriggeredGrant(TriggeredAbility<?> ability, int level) {
    }

    private final Map<ResourceLocation, Map<Ability, Integer>> grants = new HashMap<>();
    private final Map<GatedAbility, Cooldown> cooldowns = new HashMap<>();
    private final Map<GatedAbility, Integer> resolvedMaxCharges = new HashMap<>();
    private final Map<Ability, ActiveEffect> activeEffects = new HashMap<>();
    private final Map<Ability, ActiveEffect> activeEffectsView = Collections.unmodifiableMap(activeEffects);
    private final Map<GatedAbility, RequirementProgress> requirementProgress = new HashMap<>();
    private final Map<GatedAbility, RequirementProgress> requirementProgressView = Collections.unmodifiableMap(requirementProgress);
    private final Set<PassiveAbility> disabledPassives = new HashSet<>();
    private final Set<Ability> abilitiesOffHere = new HashSet<>();
    private final Set<Ability> abilitiesOffHereView = Collections.unmodifiableSet(abilitiesOffHere);
    private boolean isRestrictedByAStructure;
    private final Set<Ability> shownIndicators = new LinkedHashSet<>();
    private final Set<Ability> shownIndicatorsView = Collections.unmodifiableSet(shownIndicators);
    private final List<ActiveAbility> pinned = new ArrayList<>();
    private final SequencedMap<Ability, AbilityResourceState> resources = new LinkedHashMap<>();
    private final SequencedMap<Ability, AbilityResourceState> resourcesView = Collections.unmodifiableSequencedMap(resources);
    @Nullable
    private Map<Ability, Integer> cachedGrantedLevels;
    private int cachedGrantedLevelsGeneration = -1;
    @Nullable
    private List<TriggeredGrant> cachedTriggeredGrants;
    private int cachedTriggeredGeneration = -1;
    private boolean playerLimitsStale;
    @Nullable
    private ActiveAbility selected;
    @Nullable
    private ActiveUse activeUse;
    @Nullable
    private Object pendingUseData;

    private static AbilityData fromSerialized(Map<ResourceLocation, Map<ResourceLocation, Integer>> grantLevelsBySource,
                                              Map<ResourceLocation, Cooldown> cooldownsByAbilityId,
                                              Map<ResourceLocation, ActiveEffect> effectsByAbilityId,
                                              Map<ResourceLocation, RequirementProgress> requirementsByAbilityId,
                                              List<ResourceLocation> disabledPassiveIds,
                                              Optional<ResourceLocation> selectedId,
                                              List<ResourceLocation> pinnedIds,
                                              Map<ResourceLocation, AbilityResourceState.SavedResource> keptResourcesByAbilityId) {
        AbilityData abilityData = new AbilityData();
        grantLevelsBySource.forEach((source, abilityLevels) -> abilityLevels.forEach((abilityId, level) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability == null) {
                PlayerAbilities.LOGGER.warn("Dropping grant of unknown ability {} from source {}", abilityId, source);
            } else {
                abilityData.setGrant(source, ability, level);
            }
        }));
        cooldownsByAbilityId.forEach((abilityId, cooldown) ->
                AbilityRegistry.getGated(abilityId).ifPresent(gated -> abilityData.cooldowns.put(gated, cooldown)));
        effectsByAbilityId.forEach((abilityId, effect) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability != null) {
                abilityData.activeEffects.put(ability, effect);
            }
        });
        requirementsByAbilityId.forEach((abilityId, progress) ->
                AbilityRegistry.getGated(abilityId).ifPresent(gated -> abilityData.requirementProgress.put(gated, progress)));
        disabledPassiveIds.forEach(abilityId ->
                AbilityRegistry.getPassive(abilityId).ifPresent(abilityData.disabledPassives::add));
        selectedId.flatMap(AbilityRegistry::getActive).ifPresent(active -> abilityData.selected = active);
        pinnedIds.stream()
                .flatMap(abilityId -> AbilityRegistry.getActive(abilityId).stream())
                .distinct()
                .limit(MAX_PINNED_ABILITIES)
                .forEach(abilityData.pinned::add);
        keptResourcesByAbilityId.forEach((abilityId, savedResource) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability != null) {
                abilityData.resources.put(ability, AbilityResourceState.ofSaved(savedResource));
            }
        });
        return abilityData;
    }

    private Map<ResourceLocation, AbilityResourceState.SavedResource> keptResourcesAsIds() {
        Map<ResourceLocation, AbilityResourceState.SavedResource> keptResourcesByAbilityId = new LinkedHashMap<>();
        resources.forEach((ability, state) -> {
            boolean isKept = AbilityConfigs.resourcePersistence(ability, state.getLevel()).survivesLogout();
            if (isKept && state.getValue() > 0) {
                keptResourcesByAbilityId.put(ability.getId(), state.toSaved());
            }
        });
        return keptResourcesByAbilityId;
    }

    private Map<ResourceLocation, Map<ResourceLocation, Integer>> grantsAsIds() {
        return grants.entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                entry -> entry.getValue().entrySet().stream().collect(Collectors.toMap(
                        abilityLevel -> abilityLevel.getKey().getId(),
                        Map.Entry::getValue))));
    }

    private Map<ResourceLocation, Cooldown> cooldownsAsIds() {
        return cooldowns.entrySet().stream().collect(Collectors.toMap(
                entry -> entry.getKey().getId(),
                Map.Entry::getValue));
    }

    private Map<ResourceLocation, ActiveEffect> effectsAsIds() {
        return activeEffects.entrySet().stream().collect(Collectors.toMap(
                entry -> entry.getKey().getId(),
                Map.Entry::getValue));
    }

    private Map<ResourceLocation, RequirementProgress> requirementsAsIds() {
        return requirementProgress.entrySet().stream().collect(Collectors.toMap(
                entry -> entry.getKey().getId(),
                Map.Entry::getValue));
    }

    private List<ResourceLocation> disabledPassivesAsIds() {
        return disabledPassives.stream().map(Ability::getId).toList();
    }

    public boolean isPassiveDisabled(PassiveAbility passive) {
        return disabledPassives.contains(passive);
    }

    public boolean setPassiveDisabled(PassiveAbility passive, boolean disabled) {
        return disabled ? disabledPassives.add(passive) : disabledPassives.remove(passive);
    }

    public boolean isRestrictedByAStructure() {
        return isRestrictedByAStructure;
    }

    public void setRestrictedByAStructure(boolean isRestrictedByAStructure) {
        this.isRestrictedByAStructure = isRestrictedByAStructure;
    }

    public Set<Ability> getAbilitiesOffHere() {
        return abilitiesOffHereView;
    }

    public void setAbilitiesOffHere(Set<Ability> abilities) {
        abilitiesOffHere.clear();
        abilitiesOffHere.addAll(abilities);
    }

    public void setOffHere(Ability ability, boolean off) {
        if (off) {
            abilitiesOffHere.add(ability);
        } else {
            abilitiesOffHere.remove(ability);
        }
    }

    public boolean isOffHere(Ability ability) {
        return abilitiesOffHere.contains(ability);
    }

    public boolean isSwitchedOff(Ability ability) {
        return isOffHere(ability) || ability instanceof PassiveAbility passive && isPassiveDisabled(passive);
    }

    public Set<PassiveAbility> getDisabledPassives() {
        return Collections.unmodifiableSet(disabledPassives);
    }

    public int setGrant(ResourceLocation source, Ability ability, int level) {
        Integer previousLevel = grants.computeIfAbsent(source, key -> new HashMap<>()).put(ability, level);
        if (previousLevel == null || previousLevel != level) {
            invalidateGrantCaches();
        }
        return previousLevel == null ? 0 : previousLevel;
    }

    public boolean removeGrant(ResourceLocation source, Ability ability) {
        Map<Ability, Integer> abilityLevels = grants.get(source);
        if (abilityLevels == null || abilityLevels.remove(ability) == null) {
            return false;
        }
        invalidateGrantCaches();
        if (abilityLevels.isEmpty()) {
            grants.remove(source);
        }
        return true;
    }

    public int getEffectiveLevel(Ability ability) {
        if (!AbilityConfigs.isEnabled(ability)) {
            return 0;
        }
        return getEffectiveLevelIgnoringDisabled(ability);
    }

    public int getEffectiveLevelIgnoringDisabled(Ability ability) {
        return Math.min(getHighestGrantedLevel(ability), AbilityConfigs.maxLevel(ability));
    }

    public int getHighestGrantedLevel(Ability ability) {
        int effectiveLevel = 0;
        for (Map<Ability, Integer> abilityLevels : grants.values()) {
            Integer level = abilityLevels.get(ability);
            if (level != null && level > effectiveLevel) {
                effectiveLevel = level;
            }
        }
        return effectiveLevel;
    }

    public boolean isGranted(Ability ability) {
        return getEffectiveLevel(ability) > 0;
    }

    public Map<Ability, Integer> getGrantedLevels() {
        return new HashMap<>(getGrantedLevelsView());
    }

    public Map<Ability, Integer> getGrantedLevelsView() {
        int generation = AbilityConfigs.generation();
        Map<Ability, Integer> cached = cachedGrantedLevels;
        if (cached == null || cachedGrantedLevelsGeneration != generation) {
            Map<Ability, Integer> effectiveLevels = new HashMap<>();
            grants.values().forEach(abilityLevels -> abilityLevels.forEach((ability, level) -> {
                if (AbilityConfigs.isEnabled(ability)) {
                    effectiveLevels.merge(ability, Math.min(level, AbilityConfigs.maxLevel(ability)), Math::max);
                }
            }));
            cached = Collections.unmodifiableMap(effectiveLevels);
            cachedGrantedLevels = cached;
            cachedGrantedLevelsGeneration = generation;
        }
        return cached;
    }

    private void invalidateGrantCaches() {
        cachedGrantedLevels = null;
        cachedTriggeredGrants = null;
    }

    public void markPlayerLimitsStale() {
        playerLimitsStale = true;
    }

    public boolean arePlayerLimitsStale() {
        return playerLimitsStale;
    }

    public void clearPlayerLimitsStale() {
        playerLimitsStale = false;
    }

    public List<TriggeredGrant> getTriggeredGrants() {
        int generation = AbilityConfigs.generation();
        List<TriggeredGrant> cached = cachedTriggeredGrants;
        if (cached == null || cachedTriggeredGeneration != generation) {
            cached = getGrantedLevelsView().entrySet().stream()
                    .filter(entry -> entry.getKey() instanceof TriggeredAbility<?>)
                    .map(entry -> new TriggeredGrant((TriggeredAbility<?>) entry.getKey(), entry.getValue()))
                    .sorted(Comparator.comparing(grant -> grant.ability().getId().toString()))
                    .toList();
            cachedTriggeredGrants = cached;
            cachedTriggeredGeneration = generation;
        }
        return cached;
    }

    public Set<Ability> getGranted() {
        return grants.values().stream()
                .flatMap(abilityLevels -> abilityLevels.keySet().stream())
                .filter(AbilityConfigs::isEnabled)
                .collect(Collectors.toUnmodifiableSet());
    }

    public List<ActiveAbility> getGrantedActives() {
        return getGranted().stream()
                .filter(ActiveAbility.class::isInstance)
                .map(ActiveAbility.class::cast)
                .sorted(Comparator.comparing(active -> active.getId().toString()))
                .toList();
    }

    public Map<ResourceLocation, Map<Ability, Integer>> getGrantsBySource() {
        Map<ResourceLocation, Map<Ability, Integer>> grantsBySource = new HashMap<>();
        grants.forEach((source, abilityLevels) -> grantsBySource.put(source, Map.copyOf(abilityLevels)));
        return grantsBySource;
    }

    public Optional<ActiveAbility> getSelected() {
        return Optional.ofNullable(selected);
    }

    public void setSelected(@Nullable ActiveAbility ability) {
        this.selected = ability;
    }

    public List<ActiveAbility> getPinned() {
        return pinned.stream().filter(this::isGranted).toList();
    }

    public boolean isPinned(ActiveAbility ability) {
        return pinned.contains(ability);
    }

    public boolean pin(ActiveAbility ability) {
        if (pinned.contains(ability) || getPinned().size() >= MAX_PINNED_ABILITIES) {
            return false;
        }
        if (pinned.size() >= MAX_PINNED_ABILITIES) {
            pinned.removeIf(pinnedAbility -> !isGranted(pinnedAbility));
        }
        return pinned.add(ability);
    }

    public boolean movePin(ActiveAbility ability, int position) {
        List<ActiveAbility> visiblePins = getPinned();
        int currentPosition = visiblePins.indexOf(ability);
        if (currentPosition < 0) {
            if (!pin(ability)) {
                return false;
            }
            if (position < visiblePins.size()) {
                pinned.remove(ability);
                pinned.add(pinned.indexOf(visiblePins.get(position)), ability);
            }
            return true;
        }
        ActiveAbility occupant = visiblePins.get(Math.min(position, visiblePins.size() - 1));
        Collections.swap(pinned, pinned.indexOf(ability), pinned.indexOf(occupant));
        return true;
    }

    public void pinWhileEveryOtherGrantedActiveIsPinned(ActiveAbility newlyGranted) {
        if (getPinned().size() == getGrantedActives().size() - 1) {
            pin(newlyGranted);
        }
    }

    public void unpin(ActiveAbility ability) {
        pinned.remove(ability);
    }

    public boolean showIndicator(Ability ability) {
        return shownIndicators.add(ability);
    }

    public boolean hideIndicator(Ability ability) {
        return shownIndicators.remove(ability);
    }

    public Set<Ability> getShownIndicators() {
        return shownIndicatorsView;
    }

    public void replaceSyncedIndicators(Collection<Ability> indicators) {
        shownIndicators.clear();
        shownIndicators.addAll(indicators);
    }

    public Optional<ActiveEffect> getEffect(Ability ability) {
        return Optional.ofNullable(activeEffects.get(ability));
    }

    public void putEffect(Ability ability, ActiveEffect effect) {
        activeEffects.put(ability, effect);
    }

    public void removeEffect(Ability ability) {
        activeEffects.remove(ability);
    }

    public Map<Ability, ActiveEffect> getActiveEffects() {
        return activeEffectsView;
    }

    public boolean isCurrentEffect(Ability ability, ActiveEffect effect) {
        return activeEffects.get(ability) == effect;
    }

    public void replaceSyncedEffects(Map<Ability, ActiveEffect> effects) {
        activeEffects.clear();
        activeEffects.putAll(effects);
    }

    public void tickEffectsClient() {
        if (activeEffects.isEmpty()) {
            return;
        }
        activeEffects.values().forEach(ActiveEffect::decrementRemaining);
        activeEffects.values().removeIf(ActiveEffect::isExpired);
    }

    public Optional<RequirementProgress> getRequirementProgress(GatedAbility ability) {
        return Optional.ofNullable(requirementProgress.get(ability));
    }

    public void putRequirementProgress(GatedAbility ability, RequirementProgress progress) {
        requirementProgress.put(ability, progress);
    }

    public void removeRequirementProgress(GatedAbility ability) {
        requirementProgress.remove(ability);
    }

    public Map<GatedAbility, RequirementProgress> getRequirementProgressMap() {
        return requirementProgressView;
    }

    public boolean hasUnmetRequirements(GatedAbility ability) {
        RequirementProgress progress = requirementProgress.get(ability);
        if (progress == null) {
            return false;
        }
        int level = getEffectiveLevel(ability);
        return !progress.meets(AbilityConfigs.killRequirement(ability, level),
                AbilityConfigs.damageTakenRequirement(ability, level));
    }

    public Optional<ActiveUse> getActiveUse() {
        return Optional.ofNullable(activeUse);
    }

    public void startUse(ActiveAbility ability, int level, int totalTicks, @Nullable Vec3 startPosition) {
        activeUse = new ActiveUse(ability, level, totalTicks, startPosition);
        if (pendingUseData != null) {
            activeUse.setUseData(pendingUseData);
            pendingUseData = null;
        }
    }

    public void clearPendingUseData() {
        pendingUseData = null;
    }

    @Nullable
    public Object getUseData() {
        return activeUse != null ? activeUse.getUseData() : pendingUseData;
    }

    public void markUseCompleting() {
        if (activeUse != null) {
            activeUse.markCompleting();
        }
    }

    public void incrementUseElapsed() {
        if (activeUse != null) {
            activeUse.incrementElapsed();
        }
    }

    public void markUseHurtByInterruptingDamage() {
        if (activeUse != null) {
            activeUse.markHurtByInterruptingDamage();
        }
    }

    public void recordAnimationShownDuringUse(@Nullable ResourceLocation animationId) {
        if (activeUse != null) {
            activeUse.setAnimationId(activeUse.isCompleting() ? null : animationId);
        }
    }

    public void setUseData(@Nullable Object useData) {
        if (activeUse != null) {
            activeUse.setUseData(useData);
        } else {
            pendingUseData = useData;
        }
    }

    public void setEffectData(Ability ability, @Nullable Object effectData) {
        ActiveEffect effect = activeEffects.get(ability);
        if (effect != null) {
            effect.setEffectData(effectData);
        }
    }

    public void carryEffectData(ActiveEffect from, ActiveEffect to) {
        to.setEffectData(from.getEffectData());
    }

    public void decrementEffect(ActiveEffect effect) {
        effect.decrementRemaining();
    }

    public void clearUse() {
        activeUse = null;
    }

    public boolean isOnCooldown(GatedAbility ability) {
        Cooldown recharging = cooldowns.get(ability);
        return recharging != null && !recharging.hasChargeAvailable();
    }

    public int getAvailableCharges(GatedAbility ability) {
        Cooldown recharging = cooldowns.get(ability);
        return recharging != null ? recharging.availableCharges() : getMaxCharges(ability);
    }

    public int getMaxCharges(GatedAbility ability) {
        Cooldown recharging = cooldowns.get(ability);
        if (recharging != null) {
            return recharging.maxCharges();
        }
        Integer resolved = resolvedMaxCharges.get(ability);
        return resolved != null ? resolved
                : AbilityConfigs.maxCharges(ability, Math.max(AbilityAPI.MIN_LEVEL, getEffectiveLevel(ability)));
    }

    @Nullable
    public Integer setResolvedMaxCharges(GatedAbility ability, int maxCharges) {
        return resolvedMaxCharges.put(ability, maxCharges);
    }

    public Optional<Cooldown> getCooldown(GatedAbility ability) {
        return Optional.ofNullable(cooldowns.get(ability));
    }

    public void setCooldown(GatedAbility ability, Cooldown cooldown) {
        cooldowns.put(ability, cooldown);
    }

    public void markFull(GatedAbility ability, int maxCharges) {
        cooldowns.remove(ability);
        resolvedMaxCharges.put(ability, maxCharges);
    }

    public boolean forgetCharges(GatedAbility ability) {
        boolean hadCooldown = cooldowns.remove(ability) != null;
        return resolvedMaxCharges.remove(ability) != null || hadCooldown;
    }

    public Map<GatedAbility, Cooldown> getCooldowns() {
        return Map.copyOf(cooldowns);
    }

    public List<GatedAbility> tickCooldowns() {
        if (cooldowns.isEmpty()) {
            return List.of();
        }
        List<GatedAbility> becameUsable = null;
        Iterator<Map.Entry<GatedAbility, Cooldown>> entries = cooldowns.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<GatedAbility, Cooldown> entry = entries.next();
            Cooldown ticked = entry.getValue().decremented();
            if (!ticked.isExpired()) {
                entry.setValue(ticked);
                continue;
            }
            Cooldown recharged = ticked.withOneChargeRestoredAndTimerRestarted();
            if (!ticked.hasChargeAvailable() && recharged.hasChargeAvailable()) {
                if (becameUsable == null) {
                    becameUsable = new ArrayList<>();
                }
                becameUsable.add(entry.getKey());
            }
            if (recharged.isFull()) {
                entries.remove();
                resolvedMaxCharges.put(entry.getKey(), recharged.maxCharges());
            } else {
                entry.setValue(recharged);
            }
        }
        if (becameUsable == null) {
            return List.of();
        }
        becameUsable.sort(Comparator.comparing(Ability::getId));
        return becameUsable;
    }

    public int getResourceValue(Ability ability) {
        AbilityResourceState state = resources.get(ability);
        return state == null ? 0 : state.getValue();
    }

    @Nullable
    public AbilityResourceState getResourceState(Ability ability) {
        return resources.get(ability);
    }

    public SequencedMap<Ability, AbilityResourceState> getResourcesOldestGainFirst() {
        return resourcesView;
    }

    public AbilityResourceState getOrCreateResourceAsNewestGain(Ability ability) {
        AbilityResourceState existing = resources.remove(ability);
        AbilityResourceState state = existing == null ? new AbilityResourceState() : existing;
        resources.put(ability, state);
        return state;
    }

    public void removeResource(Ability ability) {
        resources.remove(ability);
    }

    public void applySyncedResource(Ability ability, AbilityResourceColors colors, int value, int maxValue,
                                    int holdTicksRemaining, int decayIntervalTicks, int ticksSinceDecayStep,
                                    boolean hidesWhenIdle, List<ResourceBarSegment> barSegments) {
        AbilityResourceState state = resources.get(ability);
        if (state == null || value > state.getValue()) {
            state = getOrCreateResourceAsNewestGain(ability);
        }
        state.applySynced(colors, value, maxValue, holdTicksRemaining, decayIntervalTicks, ticksSinceDecayStep,
                hidesWhenIdle, barSegments);
    }

    public void applySyncedResourceClear(Ability ability) {
        AbilityResourceState state = resources.get(ability);
        if (state != null) {
            state.applySyncedClear();
        }
    }

    public void tickResourcesClient(int idleTicksBeforeHiding) {
        if (resources.isEmpty()) {
            return;
        }
        resources.values().forEach(state -> state.tickClientDisplay(idleTicksBeforeHiding));
        resources.values().removeIf(AbilityResourceState::isFadedOut);
    }

    public void replaceSyncedState(Map<Ability, Integer> grantedLevels, Set<PassiveAbility> newDisabledPassives,
                                   Set<Ability> newAbilitiesOffHere,
                                   @Nullable ActiveAbility newSelected, List<ActiveAbility> newPinned) {
        invalidateGrantCaches();
        grants.clear();
        if (!grantedLevels.isEmpty()) {
            grants.put(CLIENT_SYNCED_SOURCE, new HashMap<>(grantedLevels));
        }
        disabledPassives.clear();
        disabledPassives.addAll(newDisabledPassives);
        setAbilitiesOffHere(newAbilitiesOffHere);
        selected = newSelected;
        pinned.clear();
        pinned.addAll(newPinned);
    }
}
