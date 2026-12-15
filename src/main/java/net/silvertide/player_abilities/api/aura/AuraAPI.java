package net.silvertide.player_abilities.api.aura;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.EffectGrant;
import net.silvertide.player_abilities.api.aura.event.AuraEndedEvent;
import net.silvertide.player_abilities.api.aura.event.AuraStartEvent;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveAura;
import net.silvertide.player_abilities.data.AuraData;
import net.silvertide.player_abilities.network.AuraSync;
import org.jetbrains.annotations.ApiStatus;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class AuraAPI {
    public static final int INFINITE_DURATION = -1;

    private static final int TICKS_AN_EFFECT_OUTLASTS_THE_NEXT_PULSE = 10;

    private AuraAPI() {
    }

    public static boolean start(ServerPlayer owner, Aura aura, int requestedDurationTicks, int requestedLevel) {
        if (aura.getId() == null) {
            throw new IllegalArgumentException("Cannot start an aura that is not registered: " + aura);
        }
        if (!isValidDuration(requestedDurationTicks) || !canHaveAuras(owner)) {
            return false;
        }
        AuraStartEvent startEvent = NeoForge.EVENT_BUS.post(new AuraStartEvent(owner, aura, hasAura(owner, aura),
                requestedDurationTicks, requestedLevel));
        int durationTicks = startEvent.getDurationTicks();
        if (startEvent.isCanceled() || !isValidDuration(durationTicks) || !canHaveAuras(owner)) {
            return false;
        }
        int clampedLevel = Math.max(AbilityAPI.MIN_LEVEL, startEvent.getLevel());
        AuraData auraData = owner.getData(AbilityAttachments.AURA_DATA);
        ActiveAura existing = auraData.get(aura);
        if (existing != null) {
            int remainingTicksBeforeRefresh = existing.getRemainingTicks();
            if (existing.refreshWithoutShorteningOrWeakeningAndCheckLevelRaised(clampedLevel, durationTicks)) {
                AuraSync.syncChangedAura(owner, aura);
            } else if (existing.getRemainingTicks() != remainingTicksBeforeRefresh && aura.showsOnHud()) {
                AuraSync.syncToOwner(owner);
            }
            return true;
        }
        ActiveAura created = new ActiveAura(aura, clampedLevel, durationTicks);
        auraData.put(created);
        AuraSync.syncChangedAura(owner, aura);
        runHook(aura, "onStarted", () -> aura.onStarted(owner, created));
        return true;
    }

    private static boolean isValidDuration(int durationTicks) {
        return durationTicks > 0 || durationTicks == INFINITE_DURATION;
    }

    public static boolean stop(ServerPlayer owner, Aura aura) {
        ActiveAura activeAura = findActive(owner, aura);
        return activeAura != null && end(owner, activeAura, AuraEndReason.STOPPED);
    }

    public static boolean hasAura(Player owner, Aura aura) {
        return findActive(owner, aura) != null;
    }

    public static Optional<AuraInstance> getAura(Player owner, Aura aura) {
        return Optional.ofNullable(findActive(owner, aura));
    }

    public static List<AuraInstance> getAuras(Player owner) {
        return List.copyOf(activeAuras(owner));
    }

    @ApiStatus.Internal
    public static void serverTick(ServerPlayer owner) {
        List<ActiveAura> aurasThisTick = activeAuras(owner);
        List<ActiveAura> aurasDueToPulse = null;
        double largestRadiusDueToPulse = 0;
        for (ActiveAura activeAura : aurasThisTick) {
            if (activeAura.countDownAndCheckPulseDue(pulseIntervalTicks(activeAura.getAura()))) {
                if (aurasDueToPulse == null) {
                    aurasDueToPulse = new ArrayList<>();
                }
                aurasDueToPulse.add(activeAura);
                largestRadiusDueToPulse = Math.max(largestRadiusDueToPulse, radius(activeAura));
            }
            activeAura.tickDown();
        }
        if (aurasDueToPulse != null) {
            pulseAll(owner, aurasDueToPulse, largestRadiusDueToPulse);
        }
        for (ActiveAura activeAura : aurasThisTick) {
            if (activeAura.isExpired()) {
                end(owner, activeAura, AuraEndReason.EXPIRED);
            }
        }
    }

    private static void pulseAll(ServerPlayer owner, List<ActiveAura> aurasDueToPulse, double largestRadius) {
        List<LivingEntity> nearbyEntities = !isPresentInWorld(owner) ? List.of() : owner.level().getEntitiesOfClass(
                LivingEntity.class, owner.getBoundingBox().inflate(largestRadius),
                entity -> entity != owner && !entity.isSpectator() && !(entity instanceof ArmorStand));
        for (ActiveAura activeAura : aurasDueToPulse) {
            pulse(owner, activeAura, nearbyEntities);
        }
    }

    private static boolean canHaveAuras(ServerPlayer owner) {
        return owner.isAlive() && !owner.isRemoved() && !owner.hasDisconnected();
    }

    @ApiStatus.Internal
    public static void endAll(ServerPlayer owner, AuraEndReason reason) {
        for (ActiveAura activeAura : activeAuras(owner)) {
            end(owner, activeAura, reason);
        }
    }

    private static boolean isPresentInWorld(ServerPlayer owner) {
        return !owner.isSpectator() && !owner.isRemoved();
    }

    private static void pulse(ServerPlayer owner, ActiveAura activeAura, List<LivingEntity> nearbyEntities) {
        if (!isCurrent(owner, activeAura)) {
            return;
        }
        Aura aura = activeAura.getAura();
        double radius = radius(activeAura);
        double radiusSquared = radius * radius;
        Set<LivingEntity> entitiesInRange = new LinkedHashSet<>();
        if (aura.affectsOwner() && isPresentInWorld(owner) && canAffect(owner, activeAura, owner)) {
            entitiesInRange.add(owner);
        }
        for (LivingEntity nearbyEntity : nearbyEntities) {
            if (affects(owner, activeAura, nearbyEntity, radiusSquared)) {
                entitiesInRange.add(nearbyEntity);
            }
        }
        for (LivingEntity previouslyAffected : activeAura.getAffectedEntities()) {
            boolean hasLeft = previouslyAffected.isRemoved() || !entitiesInRange.contains(previouslyAffected);
            if (isCurrent(owner, activeAura) && hasLeft && activeAura.stopAffecting(previouslyAffected)) {
                runHook(aura, "onEntityLeft", () -> aura.onEntityLeft(owner, activeAura, previouslyAffected));
            }
        }
        for (LivingEntity entityInRange : entitiesInRange) {
            if (isCurrent(owner, activeAura) && entityInRange.isAlive() && activeAura.startAffecting(entityInRange)) {
                runHook(aura, "onEntityEntered", () -> aura.onEntityEntered(owner, activeAura, entityInRange));
            }
        }
        if (!isCurrent(owner, activeAura)) {
            return;
        }
        List<LivingEntity> affectedEntitiesStillAlive = activeAura.getAffectedEntities().stream()
                .filter(LivingEntity::isAlive)
                .toList();
        int effectDurationFloorTicks = pulseIntervalTicks(aura) + TICKS_AN_EFFECT_OUTLASTS_THE_NEXT_PULSE;
        for (EffectGrant effectGrant : aura.getEffectGrants(activeAura.getLevel())) {
            for (LivingEntity affectedEntity : affectedEntitiesStillAlive) {
                affectedEntity.addEffect(new MobEffectInstance(effectGrant.effect(),
                        Math.max(effectGrant.durationTicks(), effectDurationFloorTicks), effectGrant.amplifier(), true,
                        effectGrant.showParticles(), effectGrant.showIcon()), owner);
            }
        }
        if (isCurrent(owner, activeAura)) {
            runHook(aura, "onPulse", () -> aura.onPulse(owner, activeAura, affectedEntitiesStillAlive));
        }
    }

    private static boolean affects(ServerPlayer owner, ActiveAura activeAura, LivingEntity entity,
                                   double radiusSquared) {
        Aura aura = activeAura.getAura();
        boolean isInRange = entity.level() == owner.level() && entity.distanceToSqr(owner) <= radiusSquared;
        return entity.isAlive() && isInRange && isTargeted(aura.getTargets(), owner, entity)
                && canAffect(owner, activeAura, entity);
    }

    private static boolean isTargeted(AuraTargets targets, ServerPlayer owner, LivingEntity entity) {
        return switch (targets) {
            case ALL -> true;
            case HOSTILE -> entity instanceof Enemy;
            case NON_HOSTILE -> !(entity instanceof Enemy);
            case ALLIES -> isAllyOf(owner, entity);
            case NON_ALLIES -> !isAllyOf(owner, entity);
        };
    }

    private static boolean isAllyOf(ServerPlayer owner, LivingEntity entity) {
        return entity.isAlliedTo(owner)
                || entity instanceof OwnableEntity ownedEntity && owner.getUUID().equals(ownedEntity.getOwnerUUID());
    }

    private static boolean end(ServerPlayer owner, ActiveAura activeAura, AuraEndReason reason) {
        Optional<AuraData> auraData = owner.getExistingData(AbilityAttachments.AURA_DATA);
        if (auraData.isEmpty() || !auraData.get().removeIfCurrent(activeAura)) {
            return false;
        }
        if (auraData.get().isEmpty()) {
            owner.removeData(AbilityAttachments.AURA_DATA);
        }
        Aura aura = activeAura.getAura();
        AuraSync.syncChangedAura(owner, aura);
        for (LivingEntity affectedEntity : activeAura.getAffectedEntities()) {
            if (activeAura.stopAffecting(affectedEntity)) {
                runHook(aura, "onEntityLeft", () -> aura.onEntityLeft(owner, activeAura, affectedEntity));
            }
        }
        runHook(aura, "onEnded", () -> aura.onEnded(owner, activeAura, reason));
        NeoForge.EVENT_BUS.post(new AuraEndedEvent(owner, activeAura, reason));
        return true;
    }

    private static boolean canAffect(ServerPlayer owner, ActiveAura activeAura, LivingEntity entity) {
        try {
            return activeAura.getAura().canAffect(owner, activeAura, entity);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Aura {} threw in canAffect; not affecting the entity",
                    activeAura.getAura().getId(), exception);
            return false;
        }
    }

    private static void runHook(Aura aura, String hookName, Runnable hook) {
        try {
            hook.run();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Aura {} threw in {}; skipping it", aura.getId(), hookName, exception);
        }
    }

    private static int pulseIntervalTicks(Aura aura) {
        return Math.max(1, aura.getPulseIntervalTicks());
    }

    private static double radius(ActiveAura activeAura) {
        return Math.max(0, activeAura.getAura().getRadius(activeAura.getLevel()));
    }

    private static List<ActiveAura> activeAuras(Player owner) {
        return owner.getExistingData(AbilityAttachments.AURA_DATA).map(AuraData::snapshot).orElse(List.of());
    }

    private static boolean isCurrent(Player owner, ActiveAura activeAura) {
        return owner.getExistingData(AbilityAttachments.AURA_DATA)
                .map(auraData -> auraData.isCurrent(activeAura))
                .orElse(false);
    }

    private static ActiveAura findActive(Player owner, Aura aura) {
        return owner.getExistingData(AbilityAttachments.AURA_DATA).map(auraData -> auraData.get(aura)).orElse(null);
    }
}
