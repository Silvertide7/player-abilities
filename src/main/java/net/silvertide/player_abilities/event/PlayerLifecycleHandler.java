package net.silvertide.player_abilities.event;

import net.minecraft.SharedConstants;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityTickJobs;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.PlayerTriggers;
import net.silvertide.player_abilities.api.event.AbilityGrantedEvent;
import net.silvertide.player_abilities.api.event.AbilityRevokedEvent;
import net.silvertide.player_abilities.attribute.UseMovementModifiers;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.config.AbilityClientConfig;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveUse;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.network.AbilitySync;
import net.silvertide.player_abilities.resource.AbilityResources;

import java.util.Set;
import java.util.stream.Collectors;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class PlayerLifecycleHandler {
    private PlayerLifecycleHandler() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            UseMovementModifiers.remove(serverPlayer);
            AbilityAPI.loadAbilitiesOffHere(serverPlayer);
            reapplyPassives(serverPlayer);
            AbilityResources.restoreKeptAfterLoad(serverPlayer);
            AbilityAPI.restartActiveEffects(serverPlayer);
            AbilityAPI.refreshChargeLimits(serverPlayer);
            AbilitySync.syncAllState(serverPlayer);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onClone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer originalPlayer) {
            if (!event.isWasDeath()) {
                AbilityAPI.cancelUse(originalPlayer);
            }
            if (event.getEntity() instanceof ServerPlayer replacementPlayer) {
                UseMovementModifiers.remove(replacementPlayer);
                AbilityResources.clearAllLostWhenPlayerIsReplaced(originalPlayer, replacementPlayer, event.isWasDeath());
            }
        }
        AbilityTickJobs.cancelPlayerJobs(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AbilityAPI.loadAbilitiesOffHere(serverPlayer);
            reapplyPassives(serverPlayer);
            AbilityResources.restoreKeptAfterLoad(serverPlayer);
            AbilityAPI.restartActiveEffects(serverPlayer);
            AbilityAPI.refreshChargeLimits(serverPlayer);
            AbilitySync.syncAllState(serverPlayer);
            AbilityAPI.fireTrigger(PlayerTriggers.RESPAWN, serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onAbilityGranted(AbilityGrantedEvent event) {
        AbilityAPI.refreshChargeLimits((ServerPlayer) event.getEntity());
    }

    @SubscribeEvent
    public static void onAbilityRevoked(AbilityRevokedEvent event) {
        AbilityAPI.refreshChargeLimits((ServerPlayer) event.getEntity());
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AbilityAPI.cancelUse(serverPlayer);
            AbilitySync.syncAllState(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AbilityAPI.cancelUse(serverPlayer);
            AbilityResources.clearAllLostOnLogout(serverPlayer);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            AbilityAPI.cancelUse(serverPlayer);
            AbilityAPI.clearEffects(serverPlayer);
            AbilityResources.clearAllLostOnDeath(serverPlayer);
            AbilityAPI.fireTrigger(PlayerTriggers.DEATH, serverPlayer, event.getSource());
        }
        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            AbilityAPI.recordKill(killer);
            AbilityAPI.fireTrigger(PlayerTriggers.KILL, killer, event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onPlayerDamagedDuringUse(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer victim) {
            AbilityAPI.recordDamageDuringUse(victim, event.getSource());
        }
    }

    @SubscribeEvent
    public static void onDamageDealt(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer victim) {
            float maxHealth = victim.getMaxHealth();
            float healthAfter = victim.getHealth();
            float healthBefore = Math.min(maxHealth, healthAfter + event.getNewDamage());
            AbilityAPI.recordDamageTaken(victim, event.getNewDamage());
            AbilityAPI.fireTrigger(PlayerTriggers.DAMAGE_TAKEN, victim,
                    new PlayerTriggers.DamageTaken(event.getNewDamage(), event.getSource()));
            AbilityAPI.fireTrigger(PlayerTriggers.HEALTH_DROPPED, victim,
                    new PlayerTriggers.HealthChange(healthBefore, healthAfter, maxHealth));
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && attacker != event.getEntity()) {
            AbilityAPI.fireTrigger(PlayerTriggers.DEALT_DAMAGE, attacker,
                    new PlayerTriggers.DamageDealt(event.getEntity(), event.getNewDamage()));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLethalDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (event.getNewDamage() < serverPlayer.getHealth() + serverPlayer.getAbsorptionAmount()) {
            return;
        }
        if (AbilityAPI.fireTrigger(PlayerTriggers.LETHAL_DAMAGE, serverPlayer,
                new PlayerTriggers.DamageTaken(event.getNewDamage(), event.getSource()))) {
            event.setNewDamage(0);
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer trackedPlayer
                && event.getEntity() instanceof ServerPlayer receiver) {
            AbilitySync.syncAbilitiesTo(trackedPlayer, receiver);
            trackedPlayer.getData(AbilityAttachments.ABILITY_DATA).getActiveUse().flatMap(ActiveUse::getAnimationId)
                    .ifPresent(animationId -> AbilitySync.startAnimationFor(receiver, trackedPlayer, animationId));
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        if (player instanceof ServerPlayer serverPlayer) {
            AbilityAPI.serverTick(serverPlayer);
        } else {
            abilityData.tickCooldowns();
            abilityData.incrementUseElapsed();
            abilityData.tickEffectsClient();
            abilityData.tickResourcesClient(
                    AbilityClientConfig.KEPT_RESOURCE_IDLE_SECONDS_BEFORE_HIDING.get() * SharedConstants.TICKS_PER_SECOND);
        }
    }

    private static void reapplyPassives(ServerPlayer player) {
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        Set<PassiveAbility> grantedPassives = abilityData.getGrantsBySource().values().stream()
                .flatMap(abilityLevels -> abilityLevels.keySet().stream())
                .filter(PassiveAbility.class::isInstance)
                .map(PassiveAbility.class::cast)
                .collect(Collectors.toSet());
        for (PassiveAbility passive : grantedPassives) {
            int effectiveLevel = abilityData.getEffectiveLevelIgnoringDisabled(passive);
            if (AbilityConfigs.isEnabled(passive) && AbilityAPI.isPassiveEnabled(player, passive)) {
                AbilityAPI.activatePassive(player, passive, effectiveLevel);
            } else {
                AbilityAPI.removeAttributeGrants(player, passive);
            }
        }
    }
}
