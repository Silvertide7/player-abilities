package net.silvertide.player_abilities.network;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraRegistry;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkRegistry;
import net.silvertide.player_abilities.api.shield.Shield;
import net.silvertide.player_abilities.api.shield.ShieldRegistry;
import net.silvertide.player_abilities.client.AbilityNotifications;
import net.silvertide.player_abilities.client.SelectionVisuals;
import net.silvertide.player_abilities.compat.player_animator.PlayerAnimatorCompat;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveAura;
import net.silvertide.player_abilities.data.ActiveEffect;
import net.silvertide.player_abilities.data.ActiveMark;
import net.silvertide.player_abilities.data.ActiveShield;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class ClientPayloadHandlers {
    private ClientPayloadHandlers() {
    }

    public static void handleSyncAbilities(SyncAbilitiesPayload payload, IPayloadContext context) {
        if (!(context.player().level().getEntity(payload.playerEntityId()) instanceof Player targetPlayer)) {
            return;
        }
        Map<Ability, Integer> grantedLevels = new HashMap<>();
        payload.grantedLevels().forEach((abilityId, level) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability != null) {
                grantedLevels.put(ability, level);
            }
        });
        Set<PassiveAbility> disabledPassives = new HashSet<>();
        payload.disabledPassiveIds().forEach(abilityId ->
                AbilityRegistry.getPassive(abilityId).ifPresent(disabledPassives::add));
        Set<Ability> offHere = payload.offHereIds().stream()
                .flatMap(abilityId -> AbilityRegistry.ABILITIES.getOptional(abilityId).stream())
                .collect(Collectors.toSet());
        ActiveAbility selected = payload.selectedId()
                .flatMap(AbilityRegistry::getActive)
                .orElse(null);
        List<ActiveAbility> pinned = payload.pinnedIds().stream()
                .flatMap(abilityId -> AbilityRegistry.getActive(abilityId).stream())
                .toList();
        targetPlayer.getData(AbilityAttachments.ABILITY_DATA)
                .replaceSyncedState(grantedLevels, disabledPassives, offHere, selected, pinned);
    }

    public static void handleSyncCooldown(SyncCooldownPayload payload, IPayloadContext context) {
        AbilityRegistry.getGated(payload.abilityId()).ifPresent(active -> {
            var abilityData = context.player().getData(AbilityAttachments.ABILITY_DATA);
            if (payload.cooldown().isExpired() && payload.cooldown().isFull()) {
                abilityData.markFull(active, payload.cooldown().maxCharges());
            } else if (payload.cooldown().isExpired()) {
                abilityData.forgetCharges(active);
            } else {
                abilityData.setCooldown(active, payload.cooldown());
            }
        });
    }

    public static void handleSyncEffects(SyncEffectsPayload payload, IPayloadContext context) {
        Map<Ability, ActiveEffect> effects = new HashMap<>();
        payload.effects().forEach((abilityId, effect) -> {
            Ability ability = AbilityRegistry.ABILITIES.get(abilityId);
            if (ability != null) {
                effects.put(ability, effect);
            }
        });
        context.player().getData(AbilityAttachments.ABILITY_DATA).replaceSyncedEffects(effects);
    }

    public static void handleSyncIndicators(SyncIndicatorsPayload payload, IPayloadContext context) {
        List<Ability> shownIndicators = payload.shownAbilityIds().stream()
                .map(AbilityRegistry.ABILITIES::get)
                .filter(Objects::nonNull)
                .toList();
        context.player().getData(AbilityAttachments.ABILITY_DATA).replaceSyncedIndicators(shownIndicators);
    }

    public static void handleSyncAbilityConfigs(SyncAbilityConfigsPayload payload, IPayloadContext context) {
        if (!context.connection().isMemoryConnection()) {
            AbilityConfigs.replaceFromSync(payload.configs());
        }
    }

    public static void handleTriggeredActivated(TriggeredActivatedPayload payload, IPayloadContext context) {
        AbilityRegistry.getGated(payload.abilityId()).ifPresent(ability ->
                AbilityNotifications.onTriggeredActivated(ability, payload.cooldownTicks()));
    }

    public static void handleAbilityReady(AbilityReadyPayload payload, IPayloadContext context) {
        AbilityRegistry.getGated(payload.abilityId()).ifPresent(AbilityNotifications::onAbilityReady);
    }

    public static void handleShowMessage(ShowMessagePayload payload, IPayloadContext context) {
        AbilityNotifications.MESSAGES.add(payload.message(), payload.colorRgb(), payload.durationTicks());
    }

    public static void handleSyncRequirement(SyncRequirementPayload payload, IPayloadContext context) {
        AbilityRegistry.getGated(payload.abilityId()).ifPresent(active -> {
            var abilityData = context.player().getData(AbilityAttachments.ABILITY_DATA);
            payload.progress().ifPresentOrElse(
                    progress -> abilityData.putRequirementProgress(active, progress),
                    () -> abilityData.removeRequirementProgress(active));
        });
    }

    public static void handleSyncResource(SyncResourcePayload payload, IPayloadContext context) {
        Ability ability = AbilityRegistry.ABILITIES.get(payload.abilityId());
        if (ability == null) {
            return;
        }
        var abilityData = context.player().getData(AbilityAttachments.ABILITY_DATA);
        if (payload.isCleared()) {
            abilityData.applySyncedResourceClear(ability);
        } else {
            AbilityConfigs.resource(ability, payload.level()).ifPresent(resource -> abilityData.applySyncedResource(ability,
                    resource.colors(), payload.value(), payload.maxValue(), payload.holdTicksRemaining(),
                    payload.decayIntervalTicks(), payload.ticksSinceDecayStep(),
                    resource.persistence().survivesLogout(), payload.barSegments()));
        }
    }

    public static void handleSyncMarks(SyncMarksPayload payload, IPayloadContext context) {
        if (!(context.player().level().getEntity(payload.markedEntityId()) instanceof LivingEntity markedEntity)) {
            return;
        }
        List<ActiveMark> syncedMarks = new ArrayList<>();
        for (SyncMarksPayload.SyncedMark syncedMark : payload.marks()) {
            Mark mark = MarkRegistry.MARKS.get(syncedMark.markId());
            if (mark != null) {
                syncedMarks.add(new ActiveMark(mark, syncedMark.applierId().orElse(null), syncedMark.level(),
                        syncedMark.stacks(), syncedMark.totalTicks(), syncedMark.remainingTicks()));
            }
        }
        if (syncedMarks.isEmpty()) {
            markedEntity.removeData(AbilityAttachments.MARK_DATA);
        } else {
            markedEntity.getData(AbilityAttachments.MARK_DATA).replaceSynced(syncedMarks);
        }
    }

    public static void handleSyncAuras(SyncAurasPayload payload, IPayloadContext context) {
        if (!(context.player().level().getEntity(payload.ownerEntityId()) instanceof Player owner)) {
            return;
        }
        List<ActiveAura> syncedAuras = new ArrayList<>();
        for (SyncAurasPayload.SyncedAura syncedAura : payload.auras()) {
            Aura aura = AuraRegistry.AURAS.get(syncedAura.auraId());
            if (aura != null) {
                syncedAuras.add(new ActiveAura(aura, syncedAura.level(), syncedAura.remainingTicks()));
            }
        }
        if (syncedAuras.isEmpty()) {
            owner.removeData(AbilityAttachments.AURA_DATA);
        } else {
            owner.getData(AbilityAttachments.AURA_DATA).replaceSynced(syncedAuras);
        }
    }

    public static void handleSyncShields(SyncShieldsPayload payload, IPayloadContext context) {
        Player player = context.player();
        List<ActiveShield> syncedShields = new ArrayList<>();
        for (SyncShieldsPayload.SyncedShield syncedShield : payload.shields()) {
            Shield shield = ShieldRegistry.SHIELDS.get(syncedShield.shieldId());
            if (shield != null) {
                syncedShields.add(new ActiveShield(shield, syncedShield.applierId().orElse(null),
                        AbilityAPI.MIN_LEVEL, syncedShield.amount(), syncedShield.maxAmount(),
                        syncedShield.remainingTicks(), syncedShield.remainingTicks()));
            }
        }
        if (syncedShields.isEmpty()) {
            player.removeData(AbilityAttachments.SHIELD_DATA);
        } else {
            player.getData(AbilityAttachments.SHIELD_DATA).replaceSynced(syncedShields);
        }
    }

    public static void handleSyncSelections(SyncSelectionsPayload payload, IPayloadContext context) {
        SelectionVisuals.replaceSynced(payload.selections());
    }

    public static void handleSyncAnimation(SyncAnimationPayload payload, IPayloadContext context) {
        Entity abilityUser = context.player().level().getEntity(payload.playerEntityId());
        payload.animationId().ifPresentOrElse(animationId -> PlayerAnimatorCompat.playAnimation(abilityUser, animationId),
                () -> PlayerAnimatorCompat.stopAnimation(abilityUser));
    }

    public static void handleSyncUseState(SyncUseStatePayload payload, IPayloadContext context) {
        var abilityData = context.player().getData(AbilityAttachments.ABILITY_DATA);
        Optional<ActiveAbility> usingAbility = payload.usingAbilityId().flatMap(AbilityRegistry::getActive);
        if (usingAbility.isPresent()) {
            abilityData.startUse(usingAbility.get(), payload.level(), payload.totalTicks(), null);
        } else {
            abilityData.clearUse();
        }
    }
}
