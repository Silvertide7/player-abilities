package net.silvertide.player_abilities.api;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.attribute.AbilityAttributeModifiers;
import net.silvertide.player_abilities.attribute.UseMovementModifiers;
import net.silvertide.player_abilities.api.event.AbilityInterruptedEvent;
import net.silvertide.player_abilities.api.event.AbilityLevelChangedEvent;
import net.silvertide.player_abilities.api.event.AbilityGrantedEvent;
import net.silvertide.player_abilities.api.event.AbilityPerformEvent;
import net.silvertide.player_abilities.api.event.AbilityPerformedEvent;
import net.silvertide.player_abilities.api.event.AbilityRevokedEvent;
import net.silvertide.player_abilities.compat.irons_spellbooks.IronsSpellbooksCompat;
import net.silvertide.player_abilities.compat.structure_shield.StructureShieldCompat;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.ActiveUse;
import net.silvertide.player_abilities.data.ActiveEffect;
import net.silvertide.player_abilities.data.RequirementProgress;
import net.silvertide.player_abilities.network.AbilitySync;
import net.silvertide.player_abilities.resource.AbilityResources;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class AbilityAPI {
    public static final int MIN_LEVEL = 1;
    public static final int DEFAULT_MESSAGE_COLOR_RGB = 0xFFFFFF;
    public static final int DEFAULT_MESSAGE_DURATION_TICKS = 60;
    public static final int LONGEST_MESSAGE_DURATION_TICKS = 200;
    public static final TagKey<DamageType> DAMAGE_THAT_NEVER_INTERRUPTS_A_USE =
            TagKey.create(Registries.DAMAGE_TYPE, PlayerAbilities.id("does_not_interrupt_use"));
    private static final String PASSIVE_MODIFIER_KIND = "passive";
    private static final int PROTECTED_STRUCTURE_CHECK_INTERVAL_TICKS = 10;
    private static final int PLAYER_LIMIT_RECONCILE_INTERVAL_TICKS = 100;
    private static final Set<FiringTrigger> FIRING_TRIGGERS = new HashSet<>();

    private record FiringTrigger(UUID playerId, TriggeredAbility<?> ability) {
    }

    private AbilityAPI() {
    }

    public static boolean grant(ServerPlayer player, ResourceLocation source, Ability ability) {
        return grant(player, source, ability, MIN_LEVEL);
    }

    public static boolean grant(ServerPlayer player, ResourceLocation source, Ability ability, int level) {
        if (ability.getId() == null) {
            PlayerAbilities.LOGGER.warn("Refusing grant from source {}: ability class {} is not registered",
                    source, ability.getClass().getName());
            return false;
        }
        int maxLevel = AbilityConfigs.maxLevel(ability);
        int grantedLevel = Mth.clamp(level, MIN_LEVEL, maxLevel);
        AbilityData abilityData = getData(player);
        int effectiveBefore = abilityData.getEffectiveLevel(ability);
        int previousSourceLevel = abilityData.setGrant(source, ability, grantedLevel);
        if (previousSourceLevel == grantedLevel) {
            return false;
        }
        if (grantedLevel != level) {
            PlayerAbilities.LOGGER.warn("Grant of {} requested level {} outside [{}, {}]; clamping to {}",
                    ability.getId(), level, MIN_LEVEL, maxLevel, grantedLevel);
        }
        int effectiveAfter = abilityData.getEffectiveLevel(ability);
        applyEffectiveLevelChange(player, abilityData, ability, effectiveBefore, effectiveAfter);
        if (effectiveBefore != effectiveAfter) {
            announceLevelChange(player, ability, effectiveBefore, effectiveAfter);
        }
        if (effectiveBefore == 0 && effectiveAfter > 0) {
            NeoForge.EVENT_BUS.post(new AbilityGrantedEvent(player, ability, effectiveAfter, source));
        }
        return true;
    }

    public static boolean revoke(ServerPlayer player, ResourceLocation source, Ability ability) {
        AbilityData abilityData = getData(player);
        int effectiveBefore = abilityData.getEffectiveLevel(ability);
        if (!abilityData.removeGrant(source, ability)) {
            return false;
        }
        int effectiveAfter = abilityData.getEffectiveLevel(ability);
        applyEffectiveLevelChange(player, abilityData, ability, effectiveBefore, effectiveAfter);
        if (effectiveBefore != effectiveAfter) {
            announceLevelChange(player, ability, effectiveBefore, effectiveAfter);
        }
        if (effectiveBefore > 0 && effectiveAfter == 0) {
            NeoForge.EVENT_BUS.post(new AbilityRevokedEvent(player, ability, effectiveBefore, source));
        }
        return true;
    }

    private static void applyEffectiveLevelChange(ServerPlayer player, AbilityData abilityData, Ability ability,
                                                  int effectiveBefore, int effectiveAfter) {
        if (effectiveBefore == effectiveAfter) {
            return;
        }
        abilityData.markPlayerLimitsStale();
        if (effectiveAfter == 0) {
            hideIndicator(player, ability);
        } else if (ability instanceof GatedAbility gated) {
            refreshChargeLimits(player, abilityData, gated, effectiveAfter);
        }
        if (effectiveBefore == 0 && ability instanceof PassiveAbility passive) {
            applyStartingState(abilityData, passive);
        }
        if (ability instanceof PassiveAbility passive && !abilityData.isSwitchedOff(passive)) {
            if (effectiveBefore > 0) {
                deactivatePassive(player, passive, effectiveBefore);
            }
            if (effectiveAfter > 0) {
                activatePassive(player, passive, effectiveAfter);
            }
        }
        if (ability instanceof ActiveAbility active) {
            if (abilityData.getActiveUse().filter(use -> use.getAbility().equals(active)).isPresent()) {
                cancelUse(player);
            }
            if (effectiveAfter == 0 && abilityData.getSelected().filter(active::equals).isPresent()) {
                abilityData.setSelected(null);
            }
            if (effectiveBefore == 0) {
                abilityData.pinWhileEveryOtherGrantedActiveIsPinned(active);
            }
        }
        if (ability instanceof GatedAbility gated && effectiveAfter == 0) {
            if (abilityData.forgetCharges(gated)) {
                AbilitySync.syncCooldown(player, gated, Cooldown.CLEARED);
            }
            if (abilityData.getRequirementProgress(gated).isPresent()) {
                abilityData.removeRequirementProgress(gated);
                AbilitySync.syncRequirementProgress(player, gated, null);
            }
        }
        if (effectiveAfter == 0) {
            AbilityResources.clear(player, ability);
        } else {
            AbilityResources.reclampToLevel(player, ability, effectiveAfter);
        }
        AbilityResources.refreshGrantsReadingOtherResources(player, ability);
        AbilitySync.syncAbilities(player);
    }

    public static boolean use(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        if (finishOrCancelUseInProgress(player, abilityData)) {
            return false;
        }
        Optional<ActiveAbility> selectedAbility = abilityData.getSelected();
        if (selectedAbility.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.player_abilities.no_ability_selected"), true);
            return false;
        }
        if (!abilityData.isGranted(selectedAbility.get())) {
            abilityData.setSelected(null);
            AbilitySync.syncAbilities(player);
            player.displayClientMessage(Component.translatable("message.player_abilities.no_ability_selected"), true);
            return false;
        }
        return beginUse(player, abilityData, selectedAbility.get());
    }

    public static boolean use(ServerPlayer player, ActiveAbility ability) {
        AbilityData abilityData = getData(player);
        if (!abilityData.isGranted(ability) || finishOrCancelUseInProgress(player, abilityData)) {
            return false;
        }
        return beginUse(player, abilityData, ability);
    }

    public static void releaseUse(ServerPlayer player) {
        finishOrCancelUseInProgress(player, getData(player));
    }

    private static boolean finishOrCancelUseInProgress(ServerPlayer player, AbilityData abilityData) {
        Optional<ActiveUse> currentUse = abilityData.getActiveUse();
        if (currentUse.isEmpty()) {
            return false;
        }
        if (currentUse.get().getAbility().getUseType() == AbilityUseType.CHANNELED) {
            finishUse(player);
        } else {
            cancelUse(player);
        }
        return true;
    }

    private static boolean beginUse(ServerPlayer player, AbilityData abilityData, ActiveAbility ability) {
        int level = abilityData.getEffectiveLevel(ability);
        abilityData.clearPendingUseData();
        Component abilityName = Component.translatable(ability.getDescriptionId());
        recordWhetherRestrictedByAStructure(player, abilityData);
        switchAbilitiesOffWhereRestricted(player, abilityData);
        if (abilityData.isOffHere(ability)) {
            player.displayClientMessage(Component.translatable(isOffForAdventureMode(player, ability)
                    ? "message.player_abilities.disabled_in_adventure_mode"
                    : "message.player_abilities.disabled_in_protected_structure", abilityName), true);
            return false;
        }
        refreshChargeLimits(player, abilityData, ability, level);
        if (!player.isCreative() && abilityData.isOnCooldown(ability)) {
            player.displayClientMessage(Component.translatable("message.player_abilities.on_cooldown", abilityName), true);
            return false;
        }
        Optional<RequirementProgress> pendingRequirements = abilityData.getRequirementProgress(ability);
        if (!player.isCreative() && pendingRequirements.isPresent()
                && !pendingRequirements.get().meets(AbilityConfigs.killRequirement(ability, level),
                AbilityConfigs.damageTakenRequirement(ability, level))) {
            player.displayClientMessage(unmetRequirementMessage(ability, level, pendingRequirements.get()), true);
            return false;
        }
        if (showUnmetCostIfAny(player, ability, level)) {
            return false;
        }
        if (isOffGroundWhenRequired(player, ability)) {
            showMustBeOnGroundMessage(player, ability);
            return false;
        }
        if (!canUseGuarded(player, ability, level)) {
            showUseFailureMessage(player, ability, level);
            return false;
        }
        if (NeoForge.EVENT_BUS.post(new AbilityPerformEvent(player, ability, level)).isCanceled()) {
            return false;
        }
        if (!abilityData.isGranted(ability)) {
            return false;
        }
        if (ability.getUseType() == AbilityUseType.INSTANT) {
            runHook(ability, "onUse", () -> ability.onUse(player, level));
            applyDeclaredEffects(player, ability, level);
            payDeclaredCosts(player, ability, level);
            if (!abilityData.isOnCooldown(ability)) {
                spendCharge(player, abilityData, ability, level);
            }
            resetRequirementProgress(player, abilityData, ability, level);
            NeoForge.EVENT_BUS.post(new AbilityPerformedEvent(player, ability, level));
            return true;
        }
        AbilityConfigs.resourceCost(ability, level).ifPresent(cost -> AbilityResources.showOnHud(player, cost.holder()));
        int useTicks = AbilityConfigs.useTicks(ability, level);
        runHook(ability, "onUseStart", () -> ability.onUseStart(player, level));
        abilityData.startUse(ability, level, useTicks, player.position());
        UseMovementModifiers.apply(player, AbilityConfigs.useMovement(ability, level));
        AbilitySync.syncUseState(player, ability, level, useTicks);
        AbilityConfigs.useAnimation(ability, level).ifPresent(animationId -> playAnimation(player, animationId));
        if (useTicks <= 0) {
            finishUse(player);
        }
        return true;
    }

    @ApiStatus.Internal
    public static void serverTick(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        if (player.tickCount % PROTECTED_STRUCTURE_CHECK_INTERVAL_TICKS == 0 || abilityData.getActiveUse().isPresent()) {
            recordWhetherRestrictedByAStructure(player, abilityData);
        }
        switchAbilitiesOffWhereRestricted(player, abilityData);
        if (abilityData.arePlayerLimitsStale() || player.tickCount % PLAYER_LIMIT_RECONCILE_INTERVAL_TICKS == 0) {
            refreshChargeLimits(player, abilityData);
            List<Ability> resourcesToResize = AbilityResources.holdersWhosePlayerMaxValueChanged(player, abilityData);
            abilityData.clearPlayerLimitsStale();
            AbilityResources.resizeToPlayerMaxValue(player, abilityData, resourcesToResize);
        }
        for (GatedAbility becameUsable : abilityData.tickCooldowns()) {
            announceReadyIfUsable(player, abilityData, becameUsable);
        }
        tickActiveUse(player, abilityData);
        tickEffects(player, abilityData);
        AbilityResources.tickDecay(player, abilityData);
    }

    @ApiStatus.Internal
    public static void recordDamageDuringUse(ServerPlayer player, DamageSource damage) {
        if (!damage.is(DAMAGE_THAT_NEVER_INTERRUPTS_A_USE)) {
            getData(player).markUseHurtByInterruptingDamage();
        }
    }

    @ApiStatus.Internal
    public static void loadAbilitiesOffHere(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        recordWhetherRestrictedByAStructure(player, abilityData);
        abilityData.setAbilitiesOffHere(abilitiesToSwitchOff(player, abilityData));
    }

    public static boolean isKeptOutByAStructureAt(ServerPlayer player, Ability ability, BlockPos pos) {
        return AbilityConfigs.disabledInProtectedStructures().contains(ability) && isRestrictedByAStructureAt(player, pos);
    }

    private static void recordWhetherRestrictedByAStructure(ServerPlayer player, AbilityData abilityData) {
        abilityData.setRestrictedByAStructure(isRestrictedByAStructureAt(player, player.blockPosition()));
    }

    private static boolean isRestrictedByAStructureAt(ServerPlayer player, BlockPos pos) {
        return !AbilityConfigs.disabledInProtectedStructures().isEmpty() && player.gameMode.isSurvival()
                && StructureShieldCompat.isProtected(player.serverLevel(), pos);
    }

    private static boolean isInAdventureMode(ServerPlayer player) {
        return player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE;
    }

    private static boolean isOffForAdventureMode(ServerPlayer player, Ability ability) {
        return isInAdventureMode(player) && AbilityConfigs.disabledInAdventureMode().contains(ability);
    }

    private static Set<Ability> abilitiesToSwitchOff(ServerPlayer player, AbilityData abilityData) {
        if (isInAdventureMode(player)) {
            return abilityData.isRestrictedByAStructure() ? AbilityConfigs.disabledInAdventureModeOrProtectedStructures()
                    : AbilityConfigs.disabledInAdventureMode();
        }
        return abilityData.isRestrictedByAStructure() ? AbilityConfigs.disabledInProtectedStructures() : Set.of();
    }

    private static void switchAbilitiesOffWhereRestricted(ServerPlayer player, AbilityData abilityData) {
        Set<Ability> offNow = abilitiesToSwitchOff(player, abilityData);
        if (offNow.equals(abilityData.getAbilitiesOffHere())) {
            return;
        }
        Set<Ability> offBefore = Set.copyOf(abilityData.getAbilitiesOffHere());
        for (Ability ability : offBefore) {
            if (!offNow.contains(ability) && abilityData.isOffHere(ability)) {
                switchOffOrBackOn(player, abilityData, ability, false);
            }
        }
        for (Ability ability : offNow) {
            if (!offBefore.contains(ability) && !abilityData.isOffHere(ability)) {
                switchOffOrBackOn(player, abilityData, ability, true);
            }
        }
        AbilitySync.syncAbilities(player);
    }

    private static void switchOffOrBackOn(ServerPlayer player, AbilityData abilityData, Ability ability, boolean isOff) {
        abilityData.setOffHere(ability, isOff);
        int level = abilityData.getEffectiveLevel(ability);
        if (level == 0) {
            return;
        }
        abilityData.markPlayerLimitsStale();
        if (isOff) {
            hideIndicator(player, ability);
        }
        if (ability instanceof PassiveAbility passive && !abilityData.isPassiveDisabled(passive)) {
            if (isOff) {
                deactivatePassive(player, passive, level);
            } else {
                activatePassive(player, passive, level);
            }
        }
        AbilityResources.clearOrRefreshAfterSwitched(player, ability);
        AbilityResources.refreshGrantsReadingOtherResources(player, ability);
    }

    private static void announceReadyIfUsable(ServerPlayer player, AbilityData abilityData, GatedAbility ability) {
        if (ability instanceof TriggeredAbility<?> && abilityData.isGranted(ability) && !abilityData.isOffHere(ability)
                && !abilityData.isOnCooldown(ability) && !abilityData.hasUnmetRequirements(ability)) {
            AbilitySync.syncAbilityReady(player, ability);
        }
    }

    private static void tickActiveUse(ServerPlayer player, AbilityData abilityData) {
        Optional<ActiveUse> activeUse = abilityData.getActiveUse();
        if (activeUse.isEmpty()) {
            return;
        }
        ActiveUse use = activeUse.get();
        ActiveAbility ability = use.getAbility();
        if (abilityData.isOffHere(ability)) {
            cancelUse(player);
            return;
        }
        if (ability.isInterruptedByDamage() && use.wasHurtByInterruptingDamage()) {
            cancelUse(player);
            return;
        }
        if (ability.requiresStationary() && hasDriftedTooFar(player, use)) {
            cancelUse(player);
            return;
        }
        if (isOffGroundWhenRequired(player, ability)) {
            showMustBeOnGroundMessage(player, ability);
            cancelUse(player);
            return;
        }
        boolean canContinueUse = canContinueUse(player, ability, use.getLevel());
        if (isNoLongerInProgress(abilityData, use)) {
            return;
        }
        if (!canContinueUse) {
            cancelUse(player);
            return;
        }
        abilityData.incrementUseElapsed();
        runHook(ability, "onUseTick",
                () -> ability.onUseTick(player, use.getLevel(), use.getElapsedTicks(), use.getTotalTicks()));
        if (isNoLongerInProgress(abilityData, use)) {
            return;
        }
        if (use.getElapsedTicks() >= use.getTotalTicks()) {
            finishUse(player);
        }
    }

    private static boolean isOffGroundWhenRequired(ServerPlayer player, ActiveAbility ability) {
        return ability.requiresOnGround() && !player.onGround();
    }

    private static void showMustBeOnGroundMessage(ServerPlayer player, ActiveAbility ability) {
        player.displayClientMessage(Component.translatable("message.player_abilities.must_be_on_ground",
                Component.translatable(ability.getDescriptionId())), true);
    }

    private static boolean hasDriftedTooFar(ServerPlayer player, ActiveUse use) {
        Vec3 startPosition = use.getStartPosition();
        if (startPosition == null) {
            return false;
        }
        double allowanceBlocks = AbilityConfigs.useDriftAllowanceBlocks(use.getAbility(), use.getLevel());
        double driftX = player.getX() - startPosition.x;
        double driftZ = player.getZ() - startPosition.z;
        return driftX * driftX + driftZ * driftZ > allowanceBlocks * allowanceBlocks;
    }

    private static boolean isNoLongerInProgress(AbilityData abilityData, ActiveUse use) {
        return abilityData.getActiveUse().filter(current -> current == use && !current.isCompleting()).isEmpty();
    }

    private static boolean canContinueUse(ServerPlayer player, ActiveAbility ability, int level) {
        try {
            if (ability.canUse(player, level)) {
                return true;
            }
            showUseFailureMessage(player, ability, level);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in canUse; cancelling its use", ability.getId(), exception);
        }
        return false;
    }

    private static void showUseFailureMessage(ServerPlayer player, ActiveAbility ability, int level) {
        Component failureMessage = useFailureMessageOrNull(player, ability, level);
        player.displayClientMessage(failureMessage != null ? failureMessage
                : Component.translatable("message.player_abilities.cannot_use",
                Component.translatable(ability.getDescriptionId())), true);
    }

    private static Component useFailureMessageOrNull(ServerPlayer player, ActiveAbility ability, int level) {
        try {
            return ability.getUseFailureMessage(player, level);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getUseFailureMessage; using the default message",
                    ability.getId(), exception);
            return null;
        }
    }

    public static void finishUse(ServerPlayer player) {
        completeUse(player, false);
    }

    public static void cancelUse(ServerPlayer player) {
        completeUse(player, true);
    }

    private static void completeUse(ServerPlayer player, boolean cancelRequested) {
        AbilityData abilityData = getData(player);
        Optional<ActiveUse> activeUse = abilityData.getActiveUse();
        if (activeUse.isEmpty() || activeUse.get().isCompleting()) {
            return;
        }
        ActiveUse use = activeUse.get();
        boolean cancelled = cancelRequested || showUnmetCostIfAny(player, use.getAbility(), use.getLevel());
        abilityData.markUseCompleting();
        UseMovementModifiers.remove(player);
        runHook(use.getAbility(), "onUseComplete", () -> use.getAbility().onUseComplete(player, use.getLevel(), cancelled));
        if (!cancelled) {
            runHook(use.getAbility(), "onUseReleased", () -> use.getAbility().onUseReleased(player, use.getLevel()));
        }
        abilityData.clearUse();
        AbilitySync.syncUseState(player, null, 0, 0);
        if (use.getAnimationId().isPresent()) {
            AbilitySync.stopAnimation(player);
        }
        if (cancelled) {
            NeoForge.EVENT_BUS.post(new AbilityInterruptedEvent(player, use.getAbility(), use.getLevel()));
        } else {
            applyDeclaredEffects(player, use.getAbility(), use.getLevel());
            payDeclaredCosts(player, use.getAbility(), use.getLevel());
            if (!abilityData.isOnCooldown(use.getAbility())) {
                spendCharge(player, abilityData, use.getAbility(), use.getLevel());
            }
            resetRequirementProgress(player, abilityData, use.getAbility(), use.getLevel());
            NeoForge.EVENT_BUS.post(new AbilityPerformedEvent(player, use.getAbility(), use.getLevel()));
        }
    }

    private static void resetRequirementProgress(ServerPlayer player, AbilityData abilityData, GatedAbility ability, int level) {
        boolean hasChargesLeft = abilityData.getMaxCharges(ability) > 1 && abilityData.getAvailableCharges(ability) > 0;
        if (player.isCreative() || hasChargesLeft) {
            return;
        }
        boolean hadProgress = abilityData.getRequirementProgress(ability).isPresent();
        if (AbilityConfigs.killRequirement(ability, level) > 0 || AbilityConfigs.damageTakenRequirement(ability, level) > 0) {
            RequirementProgress progress = new RequirementProgress(0, 0);
            abilityData.putRequirementProgress(ability, progress);
            AbilitySync.syncRequirementProgress(player, ability, progress);
        } else if (hadProgress) {
            abilityData.removeRequirementProgress(ability);
            AbilitySync.syncRequirementProgress(player, ability, null);
        }
    }

    private static Component unmetRequirementMessage(GatedAbility ability, int level, RequirementProgress progress) {
        int killsMissing = AbilityConfigs.killRequirement(ability, level) - progress.getKills();
        if (killsMissing > 0) {
            return Component.translatable("message.player_abilities.need_kills", killsMissing);
        }
        float damageMissing = AbilityConfigs.damageTakenRequirement(ability, level) - progress.getDamageTaken();
        return Component.translatable("message.player_abilities.need_damage", String.format(Locale.ROOT, "%.1f", damageMissing));
    }

    @ApiStatus.Internal
    public static void recordKill(ServerPlayer player) {
        updateRequirementProgress(player, RequirementProgress::addKill);
    }

    @ApiStatus.Internal
    public static void recordDamageTaken(ServerPlayer player, float amount) {
        updateRequirementProgress(player, progress -> progress.addDamageTaken(amount));
    }

    private static void updateRequirementProgress(ServerPlayer player, Consumer<RequirementProgress> update) {
        AbilityData abilityData = getData(player);
        if (abilityData.getRequirementProgressMap().isEmpty()) {
            return;
        }
        for (Map.Entry<GatedAbility, RequirementProgress> entry : List.copyOf(abilityData.getRequirementProgressMap().entrySet())) {
            GatedAbility ability = entry.getKey();
            RequirementProgress progress = entry.getValue();
            int killsBefore = progress.getKills();
            int visibleDamageBefore = (int) progress.getDamageTaken();
            update.accept(progress);
            int level = abilityData.getEffectiveLevel(ability);
            if (progress.meets(AbilityConfigs.killRequirement(ability, level),
                    AbilityConfigs.damageTakenRequirement(ability, level))) {
                abilityData.removeRequirementProgress(ability);
                AbilitySync.syncRequirementProgress(player, ability, null);
                announceReadyIfUsable(player, abilityData, ability);
            } else if (progress.getKills() != killsBefore || (int) progress.getDamageTaken() != visibleDamageBefore) {
                AbilitySync.syncRequirementProgress(player, ability, progress);
            }
        }
    }

    private static void applyDeclaredEffects(ServerPlayer player, GatedAbility ability, int level) {
        int durationTicks = AbilityConfigs.effectDurationTicks(player, ability, level);
        if (durationTicks > 0) {
            startEffect(player, ability, level, durationTicks);
        }
        for (EffectGrant effectGrant : AbilityConfigs.effectGrants(ability, level)) {
            player.addEffect(new MobEffectInstance(effectGrant.effect(), effectGrant.durationTicks(), effectGrant.amplifier(),
                    false, effectGrant.showParticles(), effectGrant.showIcon()));
        }
    }

    public static void activateEffect(ServerPlayer player, Ability ability, int level, int durationTicks) {
        startEffect(player, ability, level, ability instanceof GatedAbility gated
                ? AbilityConfigs.adjustedEffectDurationTicks(player, gated, level, durationTicks) : durationTicks);
    }

    private static void startEffect(ServerPlayer player, Ability ability, int level, int durationTicks) {
        AbilityData abilityData = getData(player);
        if (abilityData.isOffHere(ability)) {
            return;
        }
        turnOffRestOfExclusiveGroup(player, ability);
        Optional<ActiveEffect> existing = abilityData.getEffect(ability);
        ActiveEffect replacement = new ActiveEffect(level, durationTicks, durationTicks);
        if (existing.isPresent() && existing.get().getLevel() == level) {
            abilityData.carryEffectData(existing.get(), replacement);
            abilityData.putEffect(ability, replacement);
        } else {
            if (existing.isPresent()) {
                abilityData.removeEffect(ability);
                runEffectEndHook(player, ability, existing.get().getLevel(), false);
            }
            abilityData.putEffect(ability, replacement);
            runHook(ability, "onEffectStart", () -> ability.onEffectStart(player, level));
        }
        AbilitySync.syncEffects(player);
    }

    public static void removeEffect(ServerPlayer player, Ability ability) {
        AbilityData abilityData = getData(player);
        abilityData.getEffect(ability).ifPresent(effect -> {
            abilityData.removeEffect(ability);
            runEffectEndHook(player, ability, effect.getLevel(), false);
            AbilitySync.syncEffects(player);
        });
    }

    public static void clearEffects(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        if (abilityData.getActiveEffects().isEmpty()) {
            return;
        }
        for (Map.Entry<Ability, ActiveEffect> entry : List.copyOf(abilityData.getActiveEffects().entrySet())) {
            abilityData.removeEffect(entry.getKey());
            runEffectEndHook(player, entry.getKey(), entry.getValue().getLevel(), false);
        }
        AbilitySync.syncEffects(player);
    }

    private static void runEffectEndHook(ServerPlayer player, Ability ability, int level, boolean expired) {
        runHook(ability, "onEffectEnd", () -> ability.onEffectEnd(player, level, expired));
    }

    private static void runHook(Ability ability, String hookName, Runnable hook) {
        try {
            hook.run();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in {}; skipping it", ability.getId(), hookName, exception);
        }
    }

    private static boolean canUseGuarded(ServerPlayer player, ActiveAbility ability, int level) {
        try {
            return ability.canUse(player, level);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in canUse; refusing the use", ability.getId(), exception);
            return false;
        }
    }

    @ApiStatus.Internal
    public static void restartActiveEffects(ServerPlayer player) {
        AbilityData abilityData = getData(player);
        Map.copyOf(abilityData.getActiveEffects()).forEach((ability, effect) -> {
            if (AbilityConfigs.isEnabled(ability) && !abilityData.isOffHere(ability)) {
                runHook(ability, "onEffectStart", () -> ability.onEffectStart(player, effect.getLevel()));
            }
        });
    }

    private static void tickEffects(ServerPlayer player, AbilityData abilityData) {
        if (abilityData.getActiveEffects().isEmpty()) {
            return;
        }
        boolean anyExpired = false;
        for (Map.Entry<Ability, ActiveEffect> entry : List.copyOf(abilityData.getActiveEffects().entrySet())) {
            Ability ability = entry.getKey();
            ActiveEffect effect = entry.getValue();
            if (!AbilityConfigs.isEnabled(ability) || abilityData.isOffHere(ability)) {
                removeEffect(player, ability);
                continue;
            }
            abilityData.decrementEffect(effect);
            try {
                ability.onEffectTick(player, effect.getLevel(), effect.getRemainingTicks());
            } catch (RuntimeException exception) {
                PlayerAbilities.LOGGER.error("Ability {} threw in onEffectTick; skipping it", ability.getId(), exception);
            }
            if (effect.isExpired() && abilityData.isCurrentEffect(ability, effect)) {
                abilityData.removeEffect(ability);
                runEffectEndHook(player, ability, effect.getLevel(), true);
                anyExpired = true;
            }
        }
        if (anyExpired) {
            AbilitySync.syncEffects(player);
        }
    }

    public static Map<Ability, AbilityEffect> getActiveEffects(Player player) {
        return Collections.unmodifiableMap(getData(player).getActiveEffects());
    }

    @Nullable
    public static Object getEffectData(ServerPlayer player, Ability ability) {
        return getData(player).getEffect(ability).map(ActiveEffect::getEffectData).orElse(null);
    }

    public static void setEffectData(ServerPlayer player, Ability ability, @Nullable Object effectData) {
        getData(player).setEffectData(ability, effectData);
    }

    public static void showMessage(ServerPlayer player, Component message) {
        showMessage(player, message, DEFAULT_MESSAGE_COLOR_RGB);
    }

    public static void showMessage(ServerPlayer player, Component message, int colorRgb) {
        showMessage(player, message, colorRgb, DEFAULT_MESSAGE_DURATION_TICKS);
    }

    public static void showMessage(ServerPlayer player, Component message, int colorRgb, int durationTicks) {
        Objects.requireNonNull(message, "message");
        AbilitySync.sendMessage(player, message, colorRgb,
                Mth.clamp(durationTicks, 1, LONGEST_MESSAGE_DURATION_TICKS));
    }

    public static void playAnimation(ServerPlayer player, ResourceLocation animationId) {
        Objects.requireNonNull(animationId, "animationId");
        getData(player).recordAnimationShownDuringUse(animationId);
        AbilitySync.startAnimation(player, animationId);
    }

    public static void stopAnimation(ServerPlayer player) {
        getData(player).recordAnimationShownDuringUse(null);
        AbilitySync.stopAnimation(player);
    }

    public static void showIndicator(ServerPlayer player, Ability ability) {
        AbilityData abilityData = getData(player);
        if (abilityData.isGranted(ability) && !abilityData.isSwitchedOff(ability) && abilityData.showIndicator(ability)) {
            AbilitySync.syncIndicators(player);
        }
    }

    public static void hideIndicator(ServerPlayer player, Ability ability) {
        if (getData(player).hideIndicator(ability)) {
            AbilitySync.syncIndicators(player);
        }
    }

    public static boolean isIndicatorShown(Player player, Ability ability) {
        return getData(player).getShownIndicators().contains(ability);
    }

    public static boolean trigger(ServerPlayer player, TriggeredAbility<?> ability) {
        return trigger(player, ability, null);
    }

    public static <T> boolean trigger(ServerPlayer player, TriggeredAbility<T> ability, @Nullable T context) {
        AbilityData abilityData = getData(player);
        int level = abilityData.getEffectiveLevel(ability);
        if (level == 0 || abilityData.isOffHere(ability)) {
            return false;
        }
        refreshChargeLimits(player, abilityData, ability, level);
        if (!player.isCreative() && abilityData.isOnCooldown(ability)) {
            return false;
        }
        FiringTrigger firingTrigger = new FiringTrigger(player.getUUID(), ability);
        if (!FIRING_TRIGGERS.add(firingTrigger)) {
            return false;
        }
        try {
            return runTrigger(player, abilityData, ability, level, context);
        } finally {
            FIRING_TRIGGERS.remove(firingTrigger);
        }
    }

    private static <T> boolean runTrigger(ServerPlayer player, AbilityData abilityData, TriggeredAbility<T> ability,
                                          int level, @Nullable T context) {
        Optional<RequirementProgress> pendingRequirements = abilityData.getRequirementProgress(ability);
        if (!player.isCreative() && pendingRequirements.isPresent()
                && !pendingRequirements.get().meets(AbilityConfigs.killRequirement(ability, level),
                AbilityConfigs.damageTakenRequirement(ability, level))) {
            return false;
        }
        if (unmetResourceCost(player, ability, level).isPresent() || lacksManaForCost(player, ability, level)) {
            return false;
        }
        if (NeoForge.EVENT_BUS.post(new AbilityPerformEvent(player, ability, level)).isCanceled()) {
            return false;
        }
        if (!abilityData.isGranted(ability)) {
            return false;
        }
        runHook(ability, "onTrigger", () -> ability.onTrigger(player, level, context));
        applyDeclaredEffects(player, ability, level);
        payDeclaredCosts(player, ability, level);
        if (!abilityData.isOnCooldown(ability)) {
            spendCharge(player, abilityData, ability, level);
        }
        resetRequirementProgress(player, abilityData, ability, level);
        int lockedOutTicks = abilityData.isOnCooldown(ability)
                ? abilityData.getCooldown(ability).map(Cooldown::remainingTicks).orElse(0) : 0;
        AbilitySync.syncTriggered(player, ability, lockedOutTicks);
        NeoForge.EVENT_BUS.post(new AbilityPerformedEvent(player, ability, level));
        return true;
    }

    public static boolean fireTrigger(AbilityTrigger<Void> trigger, ServerPlayer player) {
        return fireTrigger(trigger, player, null);
    }

    public static <T> boolean fireTrigger(AbilityTrigger<T> trigger, ServerPlayer player, T context) {
        boolean anyFired = false;
        for (AbilityData.TriggeredGrant grant : getData(player).getTriggeredGrants()) {
            if (grant.ability().getTrigger() != trigger) {
                continue;
            }
            @SuppressWarnings("unchecked")
            TriggeredAbility<T> matched = (TriggeredAbility<T>) grant.ability();
            try {
                if (matched.shouldTrigger(player, grant.level(), context) && trigger(player, matched, context)) {
                    anyFired = true;
                    if (trigger.isExclusive()) {
                        return true;
                    }
                }
            } catch (RuntimeException exception) {
                PlayerAbilities.LOGGER.error("Triggered ability {} threw handling {}; skipping it",
                        matched.getId(), trigger, exception);
            }
        }
        return anyFired;
    }

    @ApiStatus.Internal
    public static void applyReloadedConfig(ServerPlayer player, Set<Ability> newlyDisabled, Set<Ability> newlyEnabled,
                                           Map<Ability, Integer> maxLevelsBeforeReload) {
        AbilityData abilityData = getData(player);
        AbilityResources.reclampAllToCurrentConfig(player);
        refreshChargeLimits(player);
        for (Ability ability : newlyDisabled) {
            int highestGrantedLevel = abilityData.getHighestGrantedLevel(ability);
            if (highestGrantedLevel == 0) {
                continue;
            }
            int levelBeforeReload = Math.min(highestGrantedLevel,
                    maxLevelsBeforeReload.getOrDefault(ability, AbilityConfigs.maxLevel(ability)));
            if (abilityData.getActiveUse().filter(use -> use.getAbility().equals(ability)).isPresent()) {
                cancelUse(player);
            }
            if (abilityData.getSelected().filter(ability::equals).isPresent()) {
                abilityData.setSelected(null);
            }
            if (abilityData.getEffect(ability).isPresent()) {
                removeEffect(player, ability);
            }
            if (ability instanceof PassiveAbility passive && !abilityData.isSwitchedOff(passive)) {
                deactivatePassive(player, passive, levelBeforeReload);
            }
            AbilityResources.clear(player, ability);
            announceLevelChange(player, ability, levelBeforeReload, 0);
        }
        for (Ability ability : newlyEnabled) {
            int level = abilityData.getEffectiveLevel(ability);
            if (level == 0) {
                continue;
            }
            if (ability instanceof PassiveAbility passive) {
                applyStartingState(abilityData, passive);
                if (!abilityData.isSwitchedOff(passive)) {
                    activatePassive(player, passive, level);
                }
            }
            announceLevelChange(player, ability, 0, level);
        }
        maxLevelsBeforeReload.forEach((ability, maxLevelBeforeReload) -> {
            int highestGrantedLevel = abilityData.getHighestGrantedLevel(ability);
            if (highestGrantedLevel == 0 || newlyEnabled.contains(ability) || !AbilityConfigs.isEnabled(ability)) {
                return;
            }
            int levelBeforeReload = Math.min(highestGrantedLevel, maxLevelBeforeReload);
            int levelNow = abilityData.getEffectiveLevel(ability);
            if (levelBeforeReload == levelNow) {
                return;
            }
            if (abilityData.getActiveUse().filter(use -> use.getAbility().equals(ability)).isPresent()) {
                cancelUse(player);
            }
            if (ability instanceof PassiveAbility passive && !abilityData.isSwitchedOff(passive)) {
                deactivatePassive(player, passive, levelBeforeReload);
                activatePassive(player, passive, levelNow);
            }
            announceLevelChange(player, ability, levelBeforeReload, levelNow);
        });
        AbilitySync.syncAbilities(player);
    }

    private static void announceLevelChange(ServerPlayer player, Ability ability, int oldLevel, int newLevel) {
        runHook(ability, "onLevelChanged", () -> ability.onLevelChanged(player, oldLevel, newLevel));
        NeoForge.EVENT_BUS.post(new AbilityLevelChangedEvent(player, ability, oldLevel, newLevel));
    }

    public static boolean isSwitchedOff(Player player, Ability ability) {
        return getData(player).isSwitchedOff(ability);
    }

    public static boolean isPassiveEnabled(Player player, PassiveAbility passive) {
        return !isSwitchedOff(player, passive);
    }

    public static int getPassiveLevel(Player player, PassiveAbility passive) {
        AbilityData abilityData = getData(player);
        return abilityData.isSwitchedOff(passive) ? 0 : abilityData.getEffectiveLevel(passive);
    }

    public static boolean setPassiveEnabled(ServerPlayer player, PassiveAbility passive, boolean enabled) {
        AbilityData abilityData = getData(player);
        boolean isOffHere = abilityData.isOffHere(passive);
        if (enabled && isOffHere) {
            return false;
        }
        if (!abilityData.setPassiveDisabled(passive, !enabled)) {
            return false;
        }
        abilityData.markPlayerLimitsStale();
        int level = abilityData.getEffectiveLevel(passive);
        if (level > 0 && !isOffHere) {
            if (enabled) {
                activatePassive(player, passive, level);
            } else {
                deactivatePassive(player, passive, level);
            }
            AbilityResources.clearOrRefreshAfterSwitched(player, passive);
            AbilityResources.refreshGrantsReadingOtherResources(player, passive);
        }
        AbilitySync.syncAbilities(player);
        return true;
    }

    @ApiStatus.Internal
    public static void activatePassive(ServerPlayer player, PassiveAbility passive, int level) {
        turnOffRestOfExclusiveGroup(player, passive);
        if (getData(player).isSwitchedOff(passive)) {
            return;
        }
        removeAttributeGrants(player, passive);
        applyAttributeGrants(player, passive, level);
        runHook(passive, "onActivated", () -> passive.onActivated(player, level));
    }

    private static void turnOffRestOfExclusiveGroup(ServerPlayer player, Ability turnedOn) {
        Optional<ResourceLocation> exclusiveGroup = AbilityConfigs.exclusiveGroup(turnedOn);
        if (exclusiveGroup.isEmpty()) {
            return;
        }
        AbilityData abilityData = getData(player);
        for (Ability other : AbilityRegistry.ABILITIES) {
            if (other != turnedOn && AbilityConfigs.exclusiveGroup(other).equals(exclusiveGroup)) {
                removeEffect(player, other);
                if (other instanceof PassiveAbility otherPassive && abilityData.getEffectiveLevelIgnoringDisabled(otherPassive) > 0) {
                    setPassiveEnabled(player, otherPassive, false);
                }
            }
        }
    }

    private static void applyStartingState(AbilityData abilityData, PassiveAbility passive) {
        if (!AbilityConfigs.playerToggleable(passive)) {
            abilityData.setPassiveDisabled(passive, isAnotherExclusiveGroupMemberOn(abilityData, passive));
        } else if (abilityData.isOffHere(passive) && isAnotherExclusiveGroupMemberOn(abilityData, passive)) {
            abilityData.setPassiveDisabled(passive, true);
        }
    }

    private static boolean isAnotherExclusiveGroupMemberOn(AbilityData abilityData, Ability ability) {
        Optional<ResourceLocation> exclusiveGroup = AbilityConfigs.exclusiveGroup(ability);
        if (exclusiveGroup.isEmpty()) {
            return false;
        }
        for (Ability other : AbilityRegistry.ABILITIES) {
            if (other != ability && AbilityConfigs.exclusiveGroup(other).equals(exclusiveGroup)
                    && (abilityData.getEffect(other).isPresent() || other instanceof PassiveAbility otherPassive
                    && abilityData.getEffectiveLevel(otherPassive) > 0 && !abilityData.isPassiveDisabled(otherPassive))) {
                return true;
            }
        }
        return false;
    }

    @ApiStatus.Internal
    public static void deactivatePassive(ServerPlayer player, PassiveAbility passive, int level) {
        removeAttributeGrants(player, passive);
        try {
            passive.onDeactivated(player, level);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in onDeactivated; skipping it", passive.getId(), exception);
        }
        hideIndicator(player, passive);
    }

    private static void applyAttributeGrants(ServerPlayer player, PassiveAbility passive, int level) {
        for (AttributeGrant attributeGrant : attributeGrantsOrEmpty(passive, level)) {
            AttributeInstance attributeInstance = attributeInstanceOrWarn(player, passive, attributeGrant.attribute());
            if (attributeInstance != null) {
                attributeInstance.addOrReplacePermanentModifier(new AttributeModifier(
                        AbilityAttributeModifiers.modifierId(passive, PASSIVE_MODIFIER_KIND, attributeGrant.attribute(), attributeGrant.operation()),
                        attributeGrant.amount(), attributeGrant.operation()));
            }
        }
    }

    @Nullable
    private static AttributeInstance attributeInstanceOrWarn(ServerPlayer player, PassiveAbility passive,
                                                             Holder<Attribute> attribute) {
        AttributeInstance attributeInstance = attribute.unwrapKey().isPresent() ? player.getAttribute(attribute) : null;
        if (attributeInstance == null) {
            PlayerAbilities.LOGGER.warn("Passive {} declares a grant for attribute {} that is unregistered or that players do not have; skipping it",
                    passive.getId(), attribute.getRegisteredName());
        }
        return attributeInstance;
    }

    private static List<AttributeGrant> attributeGrantsOrEmpty(PassiveAbility passive, int level) {
        try {
            return AbilityConfigs.attributeGrants(passive, level);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Ability {} threw in getAttributeGrants; skipping them", passive.getId(), exception);
            return List.of();
        }
    }

    @ApiStatus.Internal
    public static void removeAttributeGrants(ServerPlayer player, PassiveAbility passive) {
        AbilityAttributeModifiers.removeAll(player, passive, PASSIVE_MODIFIER_KIND);
    }

    private static void spendCharge(ServerPlayer player, AbilityData abilityData, GatedAbility ability, int level) {
        if (player.isCreative()) {
            return;
        }
        refreshChargeLimits(player, abilityData, ability, level);
        int rechargeTicks = rechargeTicks(player, ability, level);
        if (rechargeTicks <= 0) {
            return;
        }
        Cooldown afterSpending = abilityData.getCooldown(ability)
                .map(Cooldown::withOneChargeSpent)
                .orElseGet(() -> Cooldown.afterFirstChargeSpent(rechargeTicks, abilityData.getMaxCharges(ability)));
        storeCooldown(player, abilityData, ability, afterSpending);
    }

    private static int rechargeTicks(ServerPlayer player, GatedAbility ability, int level) {
        return applyCooldownAttribute(player, AbilityConfigs.cooldownTicks(player, ability, level));
    }

    public static void markPlayerLimitsStale(ServerPlayer player) {
        getData(player).markPlayerLimitsStale();
    }

    @Deprecated(since = "1.16.0", forRemoval = true)
    public static void markChargeLimitsStale(ServerPlayer player) {
        markPlayerLimitsStale(player);
    }

    @ApiStatus.Internal
    public static void refreshChargeLimits(ServerPlayer player) {
        refreshChargeLimits(player, getData(player));
    }

    private static void refreshChargeLimits(ServerPlayer player, AbilityData abilityData) {
        abilityData.getGrantedLevelsView().forEach((ability, level) -> {
            if (ability instanceof GatedAbility gated) {
                refreshChargeLimits(player, abilityData, gated, level);
            }
        });
    }

    private static void refreshChargeLimits(ServerPlayer player, AbilityData abilityData, GatedAbility ability,
                                            int level) {
        int maxCharges = AbilityConfigs.maxCharges(player, ability, level);
        Integer previousMaxCharges = abilityData.setResolvedMaxCharges(ability, maxCharges);
        Optional<Cooldown> recharging = abilityData.getCooldown(ability);
        if (recharging.isEmpty()) {
            if (previousMaxCharges == null || previousMaxCharges != maxCharges) {
                AbilitySync.syncCooldown(player, ability, Cooldown.full(maxCharges));
            }
            return;
        }
        int rechargeTicks = rechargeTicks(player, ability, level);
        Cooldown updated = recharging.get().withLimits(maxCharges,
                rechargeTicks > 0 ? rechargeTicks : recharging.get().rechargeTicks());
        if (!updated.equals(recharging.get())) {
            storeCooldown(player, abilityData, ability, updated);
            if (!recharging.get().hasChargeAvailable() && updated.hasChargeAvailable()) {
                announceReadyIfUsable(player, abilityData, ability);
            }
        }
    }

    private static void storeCooldown(ServerPlayer player, AbilityData abilityData, GatedAbility ability, Cooldown cooldown) {
        if (cooldown.isFull()) {
            abilityData.markFull(ability, cooldown.maxCharges());
            AbilitySync.syncCooldown(player, ability, Cooldown.full(cooldown.maxCharges()));
        } else {
            abilityData.setCooldown(ability, cooldown);
            AbilitySync.syncCooldown(player, ability, cooldown);
        }
    }

    public static void setCooldown(ServerPlayer player, GatedAbility ability, int ticks) {
        AbilityData abilityData = getData(player);
        int level = Math.max(MIN_LEVEL, abilityData.getEffectiveLevel(ability));
        int maxCharges = AbilityConfigs.maxCharges(player, ability, level);
        int adjustedTicks = applyCooldownAttribute(player, ticks);
        if (adjustedTicks > 0) {
            int defaultRechargeTicks = rechargeTicks(player, ability, level);
            Cooldown lockedOut = Cooldown.lockedOut(adjustedTicks, maxCharges,
                    defaultRechargeTicks > 0 ? defaultRechargeTicks : adjustedTicks);
            abilityData.setResolvedMaxCharges(ability, maxCharges);
            storeCooldown(player, abilityData, ability, lockedOut);
        } else if (abilityData.getCooldown(ability).isPresent()) {
            boolean wasLockedOut = abilityData.isOnCooldown(ability);
            storeCooldown(player, abilityData, ability, Cooldown.full(maxCharges));
            if (wasLockedOut) {
                announceReadyIfUsable(player, abilityData, ability);
            }
        }
    }

    public static boolean spendCharge(ServerPlayer player, GatedAbility ability) {
        AbilityData abilityData = getData(player);
        int level = abilityData.getEffectiveLevel(ability);
        if (level < MIN_LEVEL) {
            return false;
        }
        refreshChargeLimits(player, abilityData, ability, level);
        if (abilityData.isOnCooldown(ability)) {
            return false;
        }
        spendCharge(player, abilityData, ability, level);
        resetRequirementProgress(player, abilityData, ability, level);
        return true;
    }

    public static void addCharges(ServerPlayer player, GatedAbility ability, int amount) {
        AbilityData abilityData = getData(player);
        Optional<Cooldown> recharging = abilityData.getCooldown(ability);
        if (amount <= 0 || recharging.isEmpty()) {
            return;
        }
        boolean wasLockedOut = !recharging.get().hasChargeAvailable();
        storeCooldown(player, abilityData, ability, recharging.get().withChargesAdded(amount));
        if (wasLockedOut) {
            announceReadyIfUsable(player, abilityData, ability);
        }
    }

    public static int getCharges(Player player, GatedAbility ability) {
        return getData(player).getAvailableCharges(ability);
    }

    public static int getMaxCharges(Player player, GatedAbility ability) {
        return getData(player).getMaxCharges(ability);
    }

    public static void reduceCooldown(ServerPlayer player, GatedAbility ability, int ticks) {
        if (ticks <= 0) {
            return;
        }
        AbilityData abilityData = getData(player);
        abilityData.getCooldown(ability).ifPresent(cooldown -> {
            Cooldown reduced = cooldown.reducedKeepingFinalTick(ticks);
            abilityData.setCooldown(ability, reduced);
            AbilitySync.syncCooldown(player, ability, reduced);
        });
    }

    public static int getResourceValue(Player player, Ability ability) {
        return getData(player).getResourceValue(ability);
    }

    public static int getResourceMaxValue(Player player, Ability ability) {
        return AbilityResources.maxValue(player, ability);
    }

    public static boolean canHoldResource(Player player, Ability ability) {
        return AbilityResources.canHold(player, ability);
    }

    public static int setResourceValue(ServerPlayer player, Ability ability, int value) {
        return AbilityResources.setValue(player, ability, value);
    }

    public static int addResourceValue(ServerPlayer player, Ability ability, int amount) {
        return AbilityResources.addValue(player, ability, amount);
    }

    public static boolean setResourceBarSegments(ServerPlayer player, Ability ability, List<ResourceBarSegment> segments) {
        return AbilityResources.setBarSegments(player, ability, segments);
    }

    public static void showResourceOnHud(ServerPlayer player, Ability ability) {
        AbilityResources.showOnHud(player, ability);
    }

    public static boolean meetsResourceCost(Player player, AbilityResourceCost cost) {
        return AbilityResources.meetsCost(player, cost);
    }

    public static void payResourceCost(ServerPlayer player, AbilityResourceCost cost) {
        AbilityResources.payCost(player, cost);
    }

    private static Optional<AbilityResourceCost> unmetResourceCost(ServerPlayer player, GatedAbility ability, int level) {
        return player.isCreative() ? Optional.empty()
                : AbilityConfigs.resourceCost(ability, level).filter(cost -> !AbilityResources.meetsCost(player, cost));
    }

    private static void showUnmetResourceCost(ServerPlayer player, AbilityResourceCost unmetCost) {
        player.displayClientMessage(Component.translatable("message.player_abilities.not_enough_resource",
                Component.translatable(unmetCost.holder().getDescriptionId())), true);
        AbilityResources.showOnHud(player, unmetCost.holder());
    }

    private static boolean showUnmetCostIfAny(ServerPlayer player, GatedAbility ability, int level) {
        Optional<AbilityResourceCost> unmetResourceCost = unmetResourceCost(player, ability, level);
        if (unmetResourceCost.isPresent()) {
            showUnmetResourceCost(player, unmetResourceCost.get());
            return true;
        }
        if (lacksManaForCost(player, ability, level)) {
            player.displayClientMessage(Component.translatable("message.player_abilities.not_enough_mana"), true);
            return true;
        }
        return false;
    }

    private static void payDeclaredCosts(ServerPlayer player, GatedAbility ability, int level) {
        Optional<AbilityResourceCost> resourceCost = AbilityConfigs.resourceCost(ability, level);
        if (player.isCreative()) {
            resourceCost.ifPresent(cost -> AbilityResources.showOnHud(player, cost.holder()));
            return;
        }
        resourceCost.ifPresent(cost -> AbilityResources.payCost(player, cost));
        IronsSpellbooksCompat.spendMana(player, AbilityConfigs.manaCost(ability, level));
    }

    private static boolean lacksManaForCost(ServerPlayer player, GatedAbility ability, int level) {
        return !player.isCreative() && !IronsSpellbooksCompat.hasMana(player, AbilityConfigs.manaCost(ability, level));
    }

    private static int applyCooldownAttribute(ServerPlayer player, int baseTicks) {
        double cooldownMultiplier = Math.max(0.0, 2.0 - player.getAttributeValue(AbilityAttributes.ABILITY_COOLDOWN));
        return (int) (baseTicks * cooldownMultiplier);
    }

    @Nullable
    public static Object getUseData(ServerPlayer player) {
        return getData(player).getUseData();
    }

    public static void setUseData(ServerPlayer player, @Nullable Object useData) {
        getData(player).setUseData(useData);
    }

    public static Optional<AbilityUse> getActiveUse(Player player) {
        return getData(player).getActiveUse().map(AbilityUse.class::cast);
    }

    public static double getAbilityPower(ServerPlayer player) {
        return player.getAttributeValue(AbilityAttributes.ABILITY_POWER);
    }

    public static int getLevel(Player player, Ability ability) {
        return getData(player).getEffectiveLevel(ability);
    }

    public static Map<Ability, Integer> getGrantedLevels(Player player) {
        return getData(player).getGrantedLevels();
    }

    public static List<ActiveAbility> getGrantedActives(Player player) {
        return getData(player).getGrantedActives();
    }

    public static Map<ResourceLocation, Map<Ability, Integer>> getGrantsBySource(Player player) {
        return getData(player).getGrantsBySource();
    }

    public static Optional<ActiveAbility> getSelected(Player player) {
        return getData(player).getSelected();
    }

    public static Optional<Cooldown> getCooldown(Player player, GatedAbility ability) {
        return getData(player).getCooldown(ability);
    }

    private static AbilityData getData(Player player) {
        return player.getData(AbilityAttachments.ABILITY_DATA);
    }
}
