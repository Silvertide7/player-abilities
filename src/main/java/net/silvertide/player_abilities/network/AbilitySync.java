package net.silvertide.player_abilities.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.Cooldown;
import net.silvertide.player_abilities.api.GatedAbility;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.AbilityResourceState;
import net.silvertide.player_abilities.data.ActiveEffect;
import net.silvertide.player_abilities.data.RequirementProgress;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import java.util.stream.Collectors;

public final class AbilitySync {
    private AbilitySync() {
    }

    public static void syncAbilities(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, buildAbilitiesPayload(player));
    }

    public static void syncAbilitiesTo(ServerPlayer trackedPlayer, ServerPlayer receiver) {
        PacketDistributor.sendToPlayer(receiver, buildAbilitiesPayload(trackedPlayer));
    }

    public static void syncCooldown(ServerPlayer player, GatedAbility ability, Cooldown cooldown) {
        PacketDistributor.sendToPlayer(player, new SyncCooldownPayload(ability.getId(), cooldown));
    }

    public static void syncUseState(ServerPlayer player, @Nullable ActiveAbility usingAbility, int level, int totalTicks) {
        PacketDistributor.sendToPlayer(player, new SyncUseStatePayload(
                Optional.ofNullable(usingAbility).map(Ability::getId), level, totalTicks));
    }

    public static void startAnimation(ServerPlayer player, ResourceLocation animationId) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncAnimationPayload(player.getId(), Optional.of(animationId)));
    }

    public static void startAnimationFor(ServerPlayer receiver, ServerPlayer player, ResourceLocation animationId) {
        PacketDistributor.sendToPlayer(receiver, new SyncAnimationPayload(player.getId(), Optional.of(animationId)));
    }

    public static void stopAnimation(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new SyncAnimationPayload(player.getId(), Optional.empty()));
    }

    public static void syncEffects(ServerPlayer player) {
        Map<ResourceLocation, ActiveEffect> effects = player.getData(AbilityAttachments.ABILITY_DATA)
                .getActiveEffects().entrySet().stream()
                .collect(Collectors.toMap(entry -> entry.getKey().getId(), Map.Entry::getValue));
        PacketDistributor.sendToPlayer(player, new SyncEffectsPayload(effects));
    }

    public static void sendMessage(ServerPlayer player, Component message, int colorRgb, int durationTicks) {
        PacketDistributor.sendToPlayer(player, new ShowMessagePayload(message, colorRgb, durationTicks));
    }

    public static void syncIndicators(ServerPlayer player) {
        List<ResourceLocation> shownAbilityIds = player.getData(AbilityAttachments.ABILITY_DATA)
                .getShownIndicators().stream().map(Ability::getId).toList();
        PacketDistributor.sendToPlayer(player, new SyncIndicatorsPayload(shownAbilityIds));
    }

    public static void syncRequirementProgress(ServerPlayer player, GatedAbility ability, @Nullable RequirementProgress progress) {
        PacketDistributor.sendToPlayer(player, new SyncRequirementPayload(ability.getId(), Optional.ofNullable(progress)));
    }

    public static void syncTriggered(ServerPlayer player, GatedAbility ability, int cooldownTicks) {
        PacketDistributor.sendToPlayer(player, new TriggeredActivatedPayload(ability.getId(), cooldownTicks));
    }

    public static void syncAbilityReady(ServerPlayer player, GatedAbility ability) {
        PacketDistributor.sendToPlayer(player, new AbilityReadyPayload(ability.getId()));
    }

    public static void syncResource(ServerPlayer player, Ability ability, AbilityResourceState state) {
        PacketDistributor.sendToPlayer(player, new SyncResourcePayload(ability.getId(), state.getLevel(), state.getValue(),
                state.getMaxValue(), state.getHoldTicksRemaining(), state.getDecayIntervalTicks(),
                state.getTicksSinceDecayStep(), state.getBarSegments()));
    }

    public static void syncResourceShownEmpty(ServerPlayer player, Ability ability, int level, int maxValue) {
        PacketDistributor.sendToPlayer(player, SyncResourcePayload.shownEmpty(ability.getId(), level, maxValue));
    }

    public static void syncResourceCleared(ServerPlayer player, Ability ability) {
        PacketDistributor.sendToPlayer(player, SyncResourcePayload.cleared(ability.getId()));
    }

    public static void syncAllState(ServerPlayer player) {
        syncAbilities(player);
        syncEffects(player);
        syncIndicators(player);
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        abilityData.getCooldowns().forEach((ability, cooldown) -> syncCooldown(player, ability, cooldown));
        abilityData.getGrantedLevelsView().keySet().forEach(ability -> {
            if (ability instanceof GatedAbility gated && abilityData.getCooldown(gated).isEmpty()) {
                syncCooldown(player, gated, Cooldown.full(abilityData.getMaxCharges(gated)));
            }
        });
        abilityData.getRequirementProgressMap().forEach((ability, progress) -> syncRequirementProgress(player, ability, progress));
        abilityData.getResourcesOldestGainFirst().forEach((ability, state) -> syncResource(player, ability, state));
    }

    private static SyncAbilitiesPayload buildAbilitiesPayload(ServerPlayer player) {
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        Map<ResourceLocation, Integer> grantedLevels = abilityData.getGrantedLevelsView().entrySet().stream()
                .collect(Collectors.toMap(entry -> entry.getKey().getId(), Map.Entry::getValue));
        Set<ResourceLocation> disabledPassiveIds = abilityData.getDisabledPassives().stream()
                .map(Ability::getId).collect(Collectors.toSet());
        Set<ResourceLocation> offHereIds = abilityData.getAbilitiesOffHere().stream()
                .filter(abilityData::isGranted).map(Ability::getId).collect(Collectors.toSet());
        return new SyncAbilitiesPayload(player.getId(), grantedLevels, disabledPassiveIds, offHereIds,
                abilityData.getSelected().map(Ability::getId),
                abilityData.getPinned().stream().map(Ability::getId).toList());
    }
}
