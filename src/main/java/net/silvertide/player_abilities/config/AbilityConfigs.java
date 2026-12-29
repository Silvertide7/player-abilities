package net.silvertide.player_abilities.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.compat.irons_spellbooks.IronsSpellbooksCompat;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AttributeGrant;
import net.silvertide.player_abilities.api.EffectGrant;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.UseMovement;
import net.silvertide.player_abilities.api.GatedAbility;
import net.silvertide.player_abilities.network.SyncAbilityConfigsPayload;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class AbilityConfigs extends SimpleJsonResourceReloadListener {
    public static final String DATAPACK_DIRECTORY = "player_abilities";
    private static final AbilityConfigs INSTANCE = new AbilityConfigs();

    private static volatile Map<Ability, AbilityConfig> configs = Map.of();
    private static volatile int generation;
    private static volatile Set<Ability> disabledInAdventureMode = Set.of();
    private static volatile Set<Ability> disabledInProtectedStructures = Set.of();
    private static volatile Set<Ability> disabledInAdventureModeOrProtectedStructures = Set.of();
    private static volatile Set<Ability> pendingNewlyDisabled = Set.of();
    private static volatile Set<Ability> pendingNewlyEnabled = Set.of();
    private static volatile Map<Ability, Integer> pendingMaxLevelsBeforeReload = Map.of();
    @Nullable
    private static Set<Ability> lastServerDisabled;

    private AbilityConfigs() {
        super(new Gson(), DATAPACK_DIRECTORY);
    }

    private static final String RESOURCE_CONFIG_KEY = "resource";
    private static final String RESOURCE_COST_CONFIG_KEY = "resource_cost";
    private static final String RESOURCE_ATTRIBUTE_GRANTS_CONFIG_KEY = "resource_attribute_grants";
    private static final Set<String> KNOWN_CONFIG_KEYS = Set.of(
            "enabled", "cooldown_ticks", "max_charges", "kill_requirement", "damage_taken_requirement", "use_ticks",
            "use_movement", "use_drift_blocks", "use_animation", "can_be_countered", "mana_cost", "effect_duration_ticks", "max_level", "category", "exclusive_group", "player_toggleable", "disabled_in_adventure_mode", "disabled_in_protected_structures", "pmmo_use_requirement", "pmmo_grants",
            "puffish_grants", "attribute_grants", "effect_grants", RESOURCE_CONFIG_KEY, RESOURCE_COST_CONFIG_KEY,
            RESOURCE_ATTRIBUTE_GRANTS_CONFIG_KEY);
    private static final Map<String, Set<String>> KNOWN_NESTED_CONFIG_KEYS = Map.of(
            RESOURCE_CONFIG_KEY, Set.of("max_value", "hold_ticks", "decay_interval_ticks", "persistence"),
            RESOURCE_COST_CONFIG_KEY, Set.of("required", "consumed"),
            RESOURCE_ATTRIBUTE_GRANTS_CONFIG_KEY, Set.of("attribute", "operation", "threshold", "amount", "amount_at_max", RESOURCE_CONFIG_KEY));

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> rawEntries, ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<Ability, AbilityConfig> parsed = new HashMap<>();
        rawEntries.forEach((abilityId, json) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability == null) {
                PlayerAbilities.LOGGER.warn("Skipping player_abilities config for unknown ability {}", abilityId);
                return;
            }
            if (json.isJsonObject()) {
                json.getAsJsonObject().keySet().stream()
                        .filter(key -> !KNOWN_CONFIG_KEYS.contains(key))
                        .forEach(key -> PlayerAbilities.LOGGER.warn(
                                "player_abilities config for {} has unknown key '{}' (typo?)", abilityId, key));
                KNOWN_NESTED_CONFIG_KEYS.forEach((nestedKey, knownKeys) ->
                        nestedObjects(json.getAsJsonObject().get(nestedKey)).forEach(nestedJson ->
                                nestedJson.keySet().stream()
                                        .filter(key -> !knownKeys.contains(key))
                                        .forEach(key -> PlayerAbilities.LOGGER.warn(
                                                "player_abilities config for {} has unknown {} key '{}' (typo?)",
                                                abilityId, nestedKey, key))));
            }
            AbilityConfig.CODEC.parse(JsonOps.INSTANCE, json)
                    .resultOrPartial(error -> PlayerAbilities.LOGGER.warn(
                            "Skipping malformed player_abilities config for {}: {}", abilityId, error))
                    .ifPresent(config -> {
                        warnInapplicableKeys(ability, config);
                        logUnknownResourceAttributeGrantHolders(ability, config);
                        parsed.put(ability, config);
                    });
        });
        warnResourceCostsWhoseHolderDeclaresNoResource();
        Set<Ability> nowDisabled = disabledAbilities(parsed);
        Set<Ability> previouslyDisabled = lastServerDisabled;
        if (previouslyDisabled == null) {
            pendingNewlyDisabled = Set.of();
            pendingNewlyEnabled = Set.of();
            pendingMaxLevelsBeforeReload = Map.of();
        } else {
            pendingMaxLevelsBeforeReload = maxLevelsThatChange(parsed);
            pendingNewlyDisabled = nowDisabled.stream()
                    .filter(ability -> !previouslyDisabled.contains(ability)).collect(Collectors.toSet());
            pendingNewlyEnabled = previouslyDisabled.stream()
                    .filter(ability -> !nowDisabled.contains(ability)).collect(Collectors.toSet());
        }
        lastServerDisabled = nowDisabled;
        configs = Map.copyOf(parsed);
        disabledInAdventureMode = AbilityRegistry.ABILITIES.stream()
                .filter(AbilityConfigs::isDisabledInAdventureMode).collect(Collectors.toUnmodifiableSet());
        disabledInProtectedStructures = AbilityRegistry.ABILITIES.stream()
                .filter(AbilityConfigs::isDisabledInProtectedStructures).collect(Collectors.toUnmodifiableSet());
        disabledInAdventureModeOrProtectedStructures = Stream.concat(disabledInAdventureMode.stream(),
                disabledInProtectedStructures.stream()).collect(Collectors.toUnmodifiableSet());
        generation++;
        warnUnusableResourceAttributeGrants();
    }

    private static void warnUnusableResourceAttributeGrants() {
        AttributeSupplier playerAttributes = DefaultAttributes.getSupplier(EntityType.PLAYER);
        for (Ability ability : AbilityRegistry.ABILITIES) {
            logGrantsReadingUnregisteredAbilities(ability);
            Set<Holder<Attribute>> warnedMissingAttributes = new HashSet<>();
            Set<Ability> warnedHoldersWithoutResource = new HashSet<>();
            for (int level = AbilityAPI.MIN_LEVEL; level <= maxLevel(ability); level++) {
                Optional<AbilityResource> resource = resource(ability, level);
                for (ResourceAttributeGrant grant : resourceAttributeGrants(ability, level)) {
                    if (!playerAttributes.hasAttribute(grant.attribute()) && warnedMissingAttributes.add(grant.attribute())) {
                        PlayerAbilities.LOGGER.warn("Ability {} grants attribute {} from its resource, but players do not have that attribute",
                                ability.getId(), grant.attribute().getRegisteredName());
                    }
                    Ability holder = grant.readsResourceOf(ability);
                    if (holder != ability && !declaresResourceAtAnyLevel(holder) && warnedHoldersWithoutResource.add(holder)) {
                        PlayerAbilities.LOGGER.warn("Ability {} has resource attribute grants reading the resource of {}, which declares no resource, so they never apply",
                                ability.getId(), holder.getId());
                    }
                    if (holder == ability && resource.isPresent() && grant.threshold().flatValue() > resource.get().maxValue()) {
                        PlayerAbilities.LOGGER.warn("Ability {} at level {} grants {} from {} resource points, above its max of {}, so it never applies",
                                ability.getId(), level, grant.attribute().getRegisteredName(),
                                grant.threshold().flatValue(), resource.get().maxValue());
                    }
                }
            }
        }
    }

    private static void logGrantsReadingUnregisteredAbilities(Ability ability) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.resourceAttributeGrants().isPresent()) {
            return;
        }
        for (int level = AbilityAPI.MIN_LEVEL; level <= maxLevel(ability); level++) {
            try {
                if (ability.getResourceAttributeGrants(level).stream()
                        .anyMatch(grant -> grant.readsResourceOf(ability).getId() == null)) {
                    PlayerAbilities.LOGGER.error("Ability {} declares a resource attribute grant reading the resource of an unregistered ability; ignoring that grant",
                            ability.getId());
                    return;
                }
            } catch (RuntimeException exception) {
                return;
            }
        }
    }

    private static List<ResourceAttributeGrant> declaredResourceAttributeGrants(Ability ability, int level) {
        try {
            return ability.getResourceAttributeGrants(level).stream()
                    .filter(grant -> grant.readsResourceOf(ability).getId() != null)
                    .toList();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getResourceAttributeGrants; treating it as having none",
                    ability.getId(), exception);
            return List.of();
        }
    }

    private static List<JsonObject> nestedObjects(@Nullable JsonElement nestedJson) {
        if (nestedJson == null) {
            return List.of();
        }
        if (nestedJson.isJsonObject()) {
            return List.of(nestedJson.getAsJsonObject());
        }
        if (nestedJson.isJsonArray()) {
            return nestedJson.getAsJsonArray().asList().stream()
                    .filter(JsonElement::isJsonObject).map(JsonElement::getAsJsonObject).toList();
        }
        return List.of();
    }

    private static void warnInapplicableKeys(Ability ability, AbilityConfig config) {
        if (!(ability instanceof GatedAbility)) {
            warnInapplicable(ability, config.cooldown().cooldownTicks(), "cooldown_ticks");
            warnInapplicable(ability, config.cooldown().maxCharges(), "max_charges");
            warnInapplicable(ability, config.killRequirement(), "kill_requirement");
            warnInapplicable(ability, config.damageTakenRequirement(), "damage_taken_requirement");
            warnInapplicable(ability, config.effectDurationTicks(), "effect_duration_ticks");
            warnInapplicable(ability, config.effectGrants(), "effect_grants");
            warnInapplicable(ability, config.pmmoUseRequirement(), "pmmo_use_requirement");
            warnInapplicable(ability, config.costs().manaCost(), "mana_cost");
        } else if (config.costs().manaCost().isPresent() && !IronsSpellbooksCompat.isLoaded()) {
            PlayerAbilities.LOGGER.warn("player_abilities config for {} declares 'mana_cost', which is ignored because Iron's Spells 'n Spellbooks is not installed",
                    ability.getId());
        }
        if (!(ability instanceof ActiveAbility active) || active.getUseType() == AbilityUseType.INSTANT) {
            warnInapplicable(ability, config.use().useTicks(), "use_ticks");
            warnInapplicable(ability, config.use().useMovement(), "use_movement");
            warnInapplicable(ability, config.use().useDriftBlocks(), "use_drift_blocks");
            warnInapplicable(ability, config.use().useAnimation(), "use_animation");
            warnInapplicable(ability, config.use().canBeCountered(), "can_be_countered");
        }
        if (!(ability instanceof PassiveAbility)) {
            warnInapplicable(ability, config.attributeGrants(), "attribute_grants");
            warnInapplicable(ability, config.categoryAndSwitching().playerToggleable(), "player_toggleable");
        }
        if (!declaresResourceAtAnyLevel(ability)) {
            warnInapplicable(ability, config.resource(), RESOURCE_CONFIG_KEY);
            if (config.resourceAttributeGrants().orElse(List.of()).stream().anyMatch(grant -> grant.resource().filter(resourceId -> !resourceId.equals(ability.getId())).isEmpty())) {
                PlayerAbilities.LOGGER.warn("player_abilities config for {} has '{}' entries reading its own resource, which have no effect because it declares no resource",
                        ability.getId(), RESOURCE_ATTRIBUTE_GRANTS_CONFIG_KEY);
            }
        }
        if (!(ability instanceof GatedAbility gated) || resourceCostHoldersAtAnyLevel(gated).isEmpty()) {
            warnInapplicable(ability, config.costs().resourceCost(), RESOURCE_COST_CONFIG_KEY);
        }
    }

    private static void logUnknownResourceAttributeGrantHolders(Ability ability, AbilityConfig config) {
        config.resourceAttributeGrants().orElse(List.of()).stream()
                .flatMap(grant -> grant.resource().stream())
                .filter(resourceId -> !AbilityRegistry.ABILITIES.containsKey(resourceId))
                .forEach(resourceId -> PlayerAbilities.LOGGER.error(
                        "player_abilities config for {} has a resource attribute grant reading the resource of unknown ability {}; ignoring that grant",
                        ability.getId(), resourceId));
    }

    private static Set<Ability> resourceCostHoldersAtAnyLevel(GatedAbility ability) {
        Set<Ability> holders = new HashSet<>();
        try {
            for (int level = AbilityAPI.MIN_LEVEL; level <= ability.getMaxLevel(); level++) {
                ability.getResourceCost(level).ifPresent(cost -> holders.add(cost.holder()));
            }
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getResourceCost", ability.getId(), exception);
        }
        return holders;
    }

    private static void warnResourceCostsWhoseHolderDeclaresNoResource() {
        for (Ability ability : AbilityRegistry.ABILITIES) {
            if (ability instanceof GatedAbility gated) {
                resourceCostHoldersAtAnyLevel(gated).stream()
                        .filter(holder -> !declaresResourceAtAnyLevel(holder))
                        .forEach(holder -> PlayerAbilities.LOGGER.warn(
                                "Ability {} declares a resource cost on {}, which declares no resource, so the cost can never be met",
                                ability.getId(), holder.getId()));
            }
        }
    }

    private static boolean declaresResourceAtAnyLevel(Ability ability) {
        for (int level = AbilityAPI.MIN_LEVEL; level <= ability.getMaxLevel(); level++) {
            if (declaredResource(ability, level).isPresent()) {
                return true;
            }
        }
        return false;
    }

    private static Optional<AbilityResource> declaredResource(Ability ability, int level) {
        try {
            return ability.getResource(level);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getResource; treating it as having no resource",
                    ability.getId(), exception);
            return Optional.empty();
        }
    }

    private static void warnInapplicable(Ability ability, Optional<?> value, String key) {
        if (value.isPresent()) {
            PlayerAbilities.LOGGER.warn("player_abilities config for {} declares '{}', which has no effect on this kind of ability",
                    ability.getId(), key);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        lastServerDisabled = null;
        pendingNewlyDisabled = Set.of();
        pendingNewlyEnabled = Set.of();
        pendingMaxLevelsBeforeReload = Map.of();
    }

    public static int generation() {
        return generation;
    }

    private static Set<Ability> disabledAbilities(Map<Ability, AbilityConfig> configMap) {
        return configMap.entrySet().stream()
                .filter(entry -> !entry.getValue().enabled().orElse(true))
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    public static boolean isEnabled(Ability ability) {
        AbilityConfig config = configs.get(ability);
        return config == null || config.enabled().orElse(true);
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        SyncAbilityConfigsPayload payload = buildSyncPayload();
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, payload));
        if (event.getPlayer() != null) {
            return;
        }
        Set<Ability> newlyDisabled = pendingNewlyDisabled;
        Set<Ability> newlyEnabled = pendingNewlyEnabled;
        Map<Ability, Integer> maxLevelsBeforeReload = pendingMaxLevelsBeforeReload;
        pendingNewlyDisabled = Set.of();
        pendingNewlyEnabled = Set.of();
        pendingMaxLevelsBeforeReload = Map.of();
        event.getRelevantPlayers().forEach(player ->
                AbilityAPI.applyReloadedConfig(player, newlyDisabled, newlyEnabled, maxLevelsBeforeReload));
    }

    private static SyncAbilityConfigsPayload buildSyncPayload() {
        Map<ResourceLocation, AbilityConfig> byId = new HashMap<>();
        configs.forEach((ability, config) -> byId.put(ability.getId(), config));
        return new SyncAbilityConfigsPayload(byId);
    }

    public static void replaceFromSync(Map<ResourceLocation, AbilityConfig> configsById) {
        Map<Ability, AbilityConfig> resolved = new HashMap<>();
        configsById.forEach((abilityId, config) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability != null) {
                resolved.put(ability, config);
            }
        });
        configs = Map.copyOf(resolved);
        generation++;
    }

    public static int cooldownTicks(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.cooldown().cooldownTicks().isPresent()
                ? config.cooldown().cooldownTicks().get().resolve(level)
                : ability.getCooldownTicks(level);
    }

    public static int cooldownTicks(ServerPlayer player, GatedAbility ability, int level) {
        return adjusted(ability, "adjustCooldownTicks", cooldownTicks(ability, level), 0,
                resolved -> ability.adjustCooldownTicks(player, level, resolved));
    }

    public static int maxCharges(ServerPlayer player, GatedAbility ability, int level) {
        return adjusted(ability, "adjustMaxCharges", maxCharges(ability, level), 1,
                resolved -> ability.adjustMaxCharges(player, level, resolved));
    }

    public static int effectDurationTicks(ServerPlayer player, GatedAbility ability, int level) {
        return adjustedEffectDurationTicks(player, ability, level, effectDurationTicks(ability, level));
    }

    public static int adjustedEffectDurationTicks(ServerPlayer player, GatedAbility ability, int level, int resolvedTicks) {
        return adjusted(ability, "adjustEffectDurationTicks", resolvedTicks, 0,
                resolved -> ability.adjustEffectDurationTicks(player, level, resolved));
    }

    public static Optional<AbilityResource> resource(ServerPlayer player, Ability ability, int level) {
        return resource(ability, level).map(resource -> resource
                .withMaxValue(resourceMaxValue(player, ability, level, resource))
                .withHoldTicks(adjusted(ability, "adjustResourceHoldTicks", resource.holdTicks(), 0,
                        resolved -> ability.adjustResourceHoldTicks(player, level, resolved))));
    }

    public static int resourceMaxValue(ServerPlayer player, Ability ability, int level, AbilityResource resource) {
        return adjusted(ability, "adjustResourceMaxValue", resource.maxValue(), 1,
                resolved -> ability.adjustResourceMaxValue(player, level, resolved));
    }

    private static int adjusted(Ability ability, String hookName, int resolved, int minimum, IntUnaryOperator hook) {
        try {
            return Math.max(minimum, hook.applyAsInt(resolved));
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in {}; using the unadjusted value", ability.getId(), hookName, exception);
            return Math.max(minimum, resolved);
        }
    }

    public static int maxCharges(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        int maxCharges = config != null && config.cooldown().maxCharges().isPresent()
                ? config.cooldown().maxCharges().get().resolve(level)
                : ability.getMaxCharges(level);
        return Math.max(1, maxCharges);
    }

    public static int killRequirement(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.killRequirement().isPresent()
                ? config.killRequirement().get().resolve(level)
                : ability.getKillRequirement(level);
    }

    public static float damageTakenRequirement(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.damageTakenRequirement().isPresent()
                ? config.damageTakenRequirement().get().resolve(level)
                : ability.getDamageTakenRequirement(level);
    }

    public static int useTicks(ActiveAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.use().useTicks().isPresent()
                ? config.use().useTicks().get().resolve(level)
                : ability.getUseTicks(level);
    }

    public static boolean canBeCountered(ActiveAbility ability) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.use().canBeCountered().isPresent()) {
            return config.use().canBeCountered().get();
        }
        try {
            return ability.canBeCountered();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in canBeCountered; treating it as counterable",
                    ability.getId(), exception);
            return true;
        }
    }

    public static Optional<ResourceLocation> useAnimation(ActiveAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.use().useAnimation().isPresent()
                ? Optional.of(config.use().useAnimation().get().resolve(level))
                : ability.getUseAnimation(level);
    }

    public static UseMovement useMovement(ActiveAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.use().useMovement().isPresent()) {
            return config.use().useMovement().get().resolve(level);
        }
        try {
            UseMovement declared = ability.getUseMovement(level);
            return declared != null ? declared : UseMovement.NORMAL;
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getUseMovement; leaving movement unchanged",
                    ability.getId(), exception);
            return UseMovement.NORMAL;
        }
    }

    public static double useDriftAllowanceBlocks(ActiveAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.use().useDriftBlocks().isPresent()) {
            return config.use().useDriftBlocks().get().resolve(level);
        }
        try {
            double declared = ability.getUseDriftAllowanceBlocks(level);
            if (declared >= 0.0) {
                return declared;
            }
            PlayerAbilities.LOGGER.error("Ability {} returned drift allowance {}; using the default allowance",
                    ability.getId(), declared);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getUseDriftAllowanceBlocks; using the default allowance",
                    ability.getId(), exception);
        }
        return ActiveAbility.DEFAULT_USE_DRIFT_ALLOWANCE_BLOCKS;
    }

    public static int effectDurationTicks(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.effectDurationTicks().isPresent()
                ? config.effectDurationTicks().get().resolve(level)
                : ability.getEffectDurationTicks(level);
    }

    public static List<AttributeGrant> attributeGrants(PassiveAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.attributeGrants().isPresent()
                ? config.attributeGrants().get().stream().map(grantConfig -> grantConfig.resolve(level)).toList()
                : ability.getAttributeGrants(level);
    }

    public static List<ResourceAttributeGrant> resourceAttributeGrants(Ability ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.resourceAttributeGrants().isPresent()
                ? config.resourceAttributeGrants().get().stream().flatMap(grantConfig -> grantConfig.resolve(level).stream()).toList()
                : declaredResourceAttributeGrants(ability, level);
    }

    public static List<EffectGrant> effectGrants(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.effectGrants().isPresent()
                ? config.effectGrants().get().stream().map(grantConfig -> grantConfig.resolve(level)).toList()
                : ability.getEffectGrants(level);
    }

    public static AbilityResourcePersistence resourcePersistence(Ability ability, int level) {
        return resource(ability, level).map(AbilityResource::persistence).orElse(AbilityResourcePersistence.NONE);
    }

    public static Optional<AbilityResource> resource(Ability ability, int level) {
        Optional<AbilityResource> declared = declaredResource(ability, level);
        AbilityConfig config = configs.get(ability);
        return config != null && config.resource().isPresent()
                ? declared.map(resource -> config.resource().get().applyTo(resource, level))
                : declared;
    }

    public static Optional<AbilityResourceCost> resourceCost(GatedAbility ability, int level) {
        Optional<AbilityResourceCost> declared = ability.getResourceCost(level);
        AbilityConfig config = configs.get(ability);
        return config != null && config.costs().resourceCost().isPresent()
                ? declared.map(cost -> config.costs().resourceCost().get().applyTo(cost, level))
                : declared;
    }

    public static int manaCost(GatedAbility ability, int level) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.costs().manaCost().isPresent()
                ? config.costs().manaCost().get().resolve(level)
                : ability.getManaCost(level);
    }

    public static int maxLevel(Ability ability) {
        return maxLevelIn(configs, ability);
    }

    private static int maxLevelIn(Map<Ability, AbilityConfig> configMap, Ability ability) {
        AbilityConfig config = configMap.get(ability);
        return config != null && config.maxLevel().isPresent()
                ? config.maxLevel().get()
                : ability.getMaxLevel();
    }

    private static Map<Ability, Integer> maxLevelsThatChange(Map<Ability, AbilityConfig> reloadedConfigs) {
        Map<Ability, Integer> maxLevelsBeforeReload = new HashMap<>();
        for (Ability ability : AbilityRegistry.ABILITIES) {
            int maxLevelBeforeReload = maxLevel(ability);
            if (maxLevelBeforeReload != maxLevelIn(reloadedConfigs, ability)) {
                maxLevelsBeforeReload.put(ability, maxLevelBeforeReload);
            }
        }
        return Map.copyOf(maxLevelsBeforeReload);
    }

    public static ResourceLocation category(Ability ability) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.categoryAndSwitching().category().isPresent()
                ? config.categoryAndSwitching().category().get()
                : ability.getCategory();
    }

    public static boolean playerToggleable(PassiveAbility passive) {
        AbilityConfig config = configs.get(passive);
        if (config != null && config.categoryAndSwitching().playerToggleable().isPresent()) {
            return config.categoryAndSwitching().playerToggleable().get();
        }
        try {
            return passive.isPlayerToggleable();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in isPlayerToggleable; treating it as toggleable",
                    passive.getId(), exception);
            return true;
        }
    }

    public static Set<Ability> disabledInAdventureMode() {
        return disabledInAdventureMode;
    }

    public static Set<Ability> disabledInProtectedStructures() {
        return disabledInProtectedStructures;
    }

    public static Set<Ability> disabledInAdventureModeOrProtectedStructures() {
        return disabledInAdventureModeOrProtectedStructures;
    }

    public static boolean isDisabledInProtectedStructures(Ability ability) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.categoryAndSwitching().disabledInProtectedStructures().isPresent()) {
            return config.categoryAndSwitching().disabledInProtectedStructures().get();
        }
        try {
            return ability.isDisabledInProtectedStructures();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in isDisabledInProtectedStructures; leaving it on in protected structures",
                    ability.getId(), exception);
            return false;
        }
    }

    public static boolean isDisabledInAdventureMode(Ability ability) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.categoryAndSwitching().disabledInAdventureMode().isPresent()) {
            return config.categoryAndSwitching().disabledInAdventureMode().get();
        }
        try {
            return ability.isDisabledInAdventureMode();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in isDisabledInAdventureMode; leaving it on in adventure mode",
                    ability.getId(), exception);
            return false;
        }
    }

    public static Optional<ResourceLocation> exclusiveGroup(Ability ability) {
        AbilityConfig config = configs.get(ability);
        if (config != null && config.categoryAndSwitching().exclusiveGroup().isPresent()) {
            return config.categoryAndSwitching().exclusiveGroup();
        }
        try {
            return ability.getExclusiveGroup();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getExclusiveGroup; treating it as having none",
                    ability.getId(), exception);
            return Optional.empty();
        }
    }

    public static Optional<AbilityConfig.PmmoUseRequirement> pmmoUseRequirement(GatedAbility ability) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.pmmoUseRequirement().isPresent()
                ? config.pmmoUseRequirement()
                : ability.getDefaultPmmoUseRequirement();
    }

    public static List<AbilityConfig.PmmoGrant> pmmoGrants(Ability ability) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.pmmoGrants().isPresent()
                ? config.pmmoGrants().get()
                : ability.getDefaultPmmoGrants();
    }

    public static List<AbilityConfig.PuffishGrant> puffishGrants(Ability ability) {
        AbilityConfig config = configs.get(ability);
        return config != null && config.puffishGrants().isPresent()
                ? config.puffishGrants().get()
                : ability.getDefaultPuffishGrants();
    }
}
