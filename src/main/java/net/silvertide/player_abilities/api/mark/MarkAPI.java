package net.silvertide.player_abilities.api.mark;

import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.mark.event.MarkApplyEvent;
import net.silvertide.player_abilities.api.mark.event.MarkEndedEvent;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveMark;
import net.silvertide.player_abilities.data.MarkData;
import net.silvertide.player_abilities.network.MarkSync;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.ApiStatus;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class MarkAPI {
    public static final int INFINITE_DURATION = -1;

    private static final Map<UUID, Map<Mark, LinkedHashSet<LivingEntity>>> LIMITED_TARGETS_OLDEST_FIRST_BY_APPLIER =
            new HashMap<>();

    private MarkAPI() {
    }

    public static boolean apply(LivingEntity target, Mark mark, @Nullable LivingEntity applier, int durationTicks,
                                int level) {
        return applyOrRefresh(target, mark, applier, durationTicks, level, 1, 0);
    }

    public static boolean applyStacks(LivingEntity target, Mark mark, @Nullable LivingEntity applier,
                                      int durationTicks, int level, int stackAmount) {
        if (stackAmount < 1) {
            return false;
        }
        return applyOrRefresh(target, mark, applier, durationTicks, level, stackAmount, stackAmount);
    }

    public static boolean addStacks(LivingEntity target, Mark mark, @Nullable Entity applier, int stackAmount) {
        ActiveMark activeMark = findActive(target, mark, applier);
        if (activeMark == null || target.level().isClientSide) {
            return false;
        }
        changeStacks(target, activeMark, activeMark.getStacks() + stackAmount, MarkEndReason.REMOVED);
        return true;
    }

    public static boolean setStacks(LivingEntity target, Mark mark, @Nullable Entity applier, int stacks) {
        ActiveMark activeMark = findActive(target, mark, applier);
        if (activeMark == null || target.level().isClientSide) {
            return false;
        }
        changeStacks(target, activeMark, stacks, MarkEndReason.REMOVED);
        return true;
    }

    public static boolean consume(LivingEntity target, Mark mark, @Nullable Entity applier) {
        return endIfPresent(target, findActive(target, mark, applier), MarkEndReason.CONSUMED);
    }

    public static boolean remove(LivingEntity target, Mark mark, @Nullable Entity applier) {
        return endIfPresent(target, findActive(target, mark, applier), MarkEndReason.REMOVED);
    }

    public static boolean remove(LivingEntity target, MarkInstance instance) {
        return instance instanceof ActiveMark activeMark && endIfPresent(target, activeMark, MarkEndReason.REMOVED);
    }

    public static boolean hasMark(LivingEntity entity, Mark mark) {
        return entity.getExistingData(AbilityAttachments.MARK_DATA).map(markData -> markData.hasAny(mark)).orElse(false);
    }

    public static boolean hasMark(LivingEntity entity, Mark mark, @Nullable Entity applier) {
        return findActive(entity, mark, applier) != null;
    }

    public static Optional<MarkInstance> getMark(LivingEntity entity, Mark mark, @Nullable Entity applier) {
        return Optional.ofNullable(findActive(entity, mark, applier));
    }

    public static List<MarkInstance> getMarks(LivingEntity entity) {
        return List.copyOf(activeMarks(entity));
    }

    public static int getStacks(LivingEntity entity, Mark mark, @Nullable Entity applier) {
        ActiveMark activeMark = findActive(entity, mark, applier);
        return activeMark == null ? 0 : activeMark.getStacks();
    }

    @ApiStatus.Internal
    public static void serverTick(LivingEntity target) {
        for (ActiveMark activeMark : activeMarks(target)) {
            if (!isCurrent(target, activeMark)) {
                continue;
            }
            Mark mark = activeMark.getMark();
            runHook(mark, "onTick", () -> mark.onTick(target, activeMark));
            if (!isCurrent(target, activeMark) || !activeMark.tickDownAndCheckExpired()) {
                continue;
            }
            int stackDecayIntervalTicks = mark.getStackDecayIntervalTicks();
            if (stackDecayIntervalTicks > Mark.STACK_DECAY_DISABLED) {
                if (activeMark.getStacks() > 1) {
                    activeMark.countDownToNextStackDecay(stackDecayIntervalTicks);
                }
                changeStacks(target, activeMark, activeMark.getStacks() - 1, MarkEndReason.EXPIRED);
            } else {
                end(target, activeMark, MarkEndReason.EXPIRED);
            }
        }
    }

    @ApiStatus.Internal
    public static float modifyIncomingDamage(LivingEntity target, DamageSource damageSource, float amount) {
        float modifiedAmount = amount;
        for (ActiveMark activeMark : activeMarks(target)) {
            if (isCurrent(target, activeMark)) {
                modifiedAmount = modifyIncomingDamageGuarded(target, activeMark, damageSource, modifiedAmount);
            }
        }
        return modifiedAmount;
    }

    @ApiStatus.Internal
    public static void notifyDamageTaken(LivingEntity target, DamageSource damageSource, float amount) {
        for (ActiveMark activeMark : activeMarks(target)) {
            if (isCurrent(target, activeMark)) {
                runHook(activeMark.getMark(), "onDamageTaken",
                        () -> activeMark.getMark().onDamageTaken(target, activeMark, damageSource, amount));
            }
        }
    }

    @ApiStatus.Internal
    public static void notifyDeathThenEndAll(LivingEntity target, DamageSource damageSource) {
        List<ActiveMark> marksAtDeath = activeMarks(target);
        for (ActiveMark activeMark : marksAtDeath) {
            if (isCurrent(target, activeMark)) {
                runHook(activeMark.getMark(), "onDeath", () -> activeMark.getMark().onDeath(target, activeMark, damageSource));
            }
        }
        for (ActiveMark activeMark : marksAtDeath) {
            end(target, activeMark, MarkEndReason.TARGET_DIED);
        }
    }

    @ApiStatus.Internal
    public static void discardAllWithoutEnding(LivingEntity target) {
        for (ActiveMark activeMark : activeMarks(target)) {
            stopTrackingLimitedTarget(activeMark, target);
        }
        target.removeData(AbilityAttachments.MARK_DATA);
    }

    @ApiStatus.Internal
    public static void clearTargetLimitTracking() {
        LIMITED_TARGETS_OLDEST_FIRST_BY_APPLIER.clear();
    }

    private static boolean applyOrRefresh(LivingEntity target, Mark mark, @Nullable LivingEntity applier,
                                          int requestedDurationTicks, int requestedLevel, int stacksWhenNew,
                                          int stacksAddedWhenExisting) {
        if (mark.getId() == null) {
            throw new IllegalArgumentException("Cannot apply a mark that is not registered: " + mark);
        }
        if (target.level().isClientSide || !target.isAlive() || !target.isAddedToLevel()
                || !isValidDuration(requestedDurationTicks)) {
            return false;
        }
        UUID applierId = applier == null ? null : applier.getUUID();
        MarkApplyEvent applyEvent = NeoForge.EVENT_BUS.post(new MarkApplyEvent(target, mark, applier,
                findActive(target, mark, applierId) != null, requestedDurationTicks, requestedLevel));
        int durationTicks = applyEvent.getDurationTicks();
        if (applyEvent.isCanceled() || !isValidDuration(durationTicks)) {
            return false;
        }
        int clampedLevel = Math.max(AbilityAPI.MIN_LEVEL, applyEvent.getLevel());
        if (findActive(target, mark, applierId) == null) {
            endOldestTargetsToMakeRoomForOneMore(mark, applierId);
            if (!target.isAlive() || !hasRoomForOneMoreTarget(mark, applierId)) {
                return false;
            }
        }
        MarkData markData = target.getData(AbilityAttachments.MARK_DATA);
        ActiveMark existing = markData.get(mark, applierId);
        if (existing != null) {
            existing.refreshWithoutShorteningOrWeakening(applierId, clampedLevel, durationTicks);
            MarkSync.markDirty(target);
            if (stacksAddedWhenExisting > 0) {
                changeStacks(target, existing, existing.getStacks() + stacksAddedWhenExisting, MarkEndReason.REMOVED);
            }
            return true;
        }
        int maxStacks = maxStacks(mark);
        ActiveMark created = new ActiveMark(mark, applierId, clampedLevel, Mth.clamp(stacksWhenNew, 1, maxStacks),
                durationTicks, durationTicks);
        markData.put(created);
        startTrackingLimitedTarget(created, target);
        MarkSync.markDirty(target);
        runHook(mark, "onApplied", () -> mark.onApplied(target, created));
        boolean reachedMaxByStacking = stacksAddedWhenExisting > 0 && created.getStacks() >= maxStacks;
        if (reachedMaxByStacking && mark.isConsumedAtMaxStacks()) {
            end(target, created, MarkEndReason.CONSUMED);
        }
        return true;
    }

    private static void changeStacks(LivingEntity target, ActiveMark activeMark, int requestedStacks,
                                     MarkEndReason reasonWhenNoStacksRemain) {
        Mark mark = activeMark.getMark();
        int maxStacks = maxStacks(mark);
        int previousStacks = activeMark.getStacks();
        int newStacks = Mth.clamp(requestedStacks, 0, maxStacks);
        boolean gainsStacksUpToMax = requestedStacks > previousStacks && newStacks >= maxStacks;
        if (newStacks != previousStacks) {
            activeMark.setStacks(newStacks);
            MarkSync.markDirty(target);
            runHook(mark, "onStacksChanged", () -> mark.onStacksChanged(target, activeMark, previousStacks));
        }
        if (!isCurrent(target, activeMark)) {
            return;
        }
        int stacksAfterHook = activeMark.getStacks();
        if (stacksAfterHook == 0) {
            end(target, activeMark, reasonWhenNoStacksRemain);
        } else if (gainsStacksUpToMax && stacksAfterHook >= maxStacks && mark.isConsumedAtMaxStacks()) {
            end(target, activeMark, MarkEndReason.CONSUMED);
        }
    }

    private static boolean endIfPresent(LivingEntity target, @Nullable ActiveMark activeMark, MarkEndReason reason) {
        return activeMark != null && !target.level().isClientSide && end(target, activeMark, reason);
    }

    private static boolean end(LivingEntity target, ActiveMark activeMark, MarkEndReason reason) {
        Optional<MarkData> markData = target.getExistingData(AbilityAttachments.MARK_DATA);
        if (markData.isEmpty() || !markData.get().removeIfCurrent(activeMark)) {
            return false;
        }
        if (markData.get().isEmpty()) {
            target.removeData(AbilityAttachments.MARK_DATA);
        }
        stopTrackingLimitedTarget(activeMark, target);
        MarkSync.markDirty(target);
        runHook(activeMark.getMark(), "onEnded", () -> activeMark.getMark().onEnded(target, activeMark, reason));
        NeoForge.EVENT_BUS.post(new MarkEndedEvent(target, activeMark, reason));
        return true;
    }

    private static int maxStacks(Mark mark) {
        return Math.max(1, mark.getMaxStacks());
    }

    private static List<ActiveMark> activeMarks(LivingEntity entity) {
        return entity.getExistingData(AbilityAttachments.MARK_DATA).map(MarkData::snapshot).orElse(List.of());
    }

    private static boolean isCurrent(LivingEntity target, ActiveMark activeMark) {
        return target.getExistingData(AbilityAttachments.MARK_DATA)
                .map(markData -> markData.isCurrent(activeMark))
                .orElse(false);
    }

    @Nullable
    private static ActiveMark findActive(LivingEntity entity, Mark mark, @Nullable Entity applier) {
        return findActive(entity, mark, applier == null ? null : applier.getUUID());
    }

    @Nullable
    private static ActiveMark findActive(LivingEntity entity, Mark mark, @Nullable UUID applierId) {
        return entity.getExistingData(AbilityAttachments.MARK_DATA)
                .map(markData -> markData.get(mark, applierId))
                .orElse(null);
    }

    private static boolean isValidDuration(int durationTicks) {
        return durationTicks > 0 || durationTicks == INFINITE_DURATION;
    }

    private static boolean limitsTargetsFor(Mark mark, @Nullable UUID applierId) {
        return applierId != null && mark.getScope() == MarkScope.PER_APPLIER
                && mark.getMaxTargetsPerApplier() > Mark.UNLIMITED_TARGETS_PER_APPLIER;
    }

    private static void endOldestTargetsToMakeRoomForOneMore(Mark mark, @Nullable UUID applierId) {
        if (!limitsTargetsFor(mark, applierId)) {
            return;
        }
        int targetsOverLimit = limitedTargetsOldestFirst(mark, applierId).size() - mark.getMaxTargetsPerApplier() + 1;
        for (int ended = 0; ended < targetsOverLimit; ended++) {
            LinkedHashSet<LivingEntity> targetsOldestFirst = limitedTargetsOldestFirst(mark, applierId);
            if (targetsOldestFirst.size() < mark.getMaxTargetsPerApplier()) {
                return;
            }
            LivingEntity oldestTarget = targetsOldestFirst.getFirst();
            ActiveMark oldestMark = findActive(oldestTarget, mark, applierId);
            if (oldestMark == null || !end(oldestTarget, oldestMark, MarkEndReason.REMOVED)) {
                targetsOldestFirst.remove(oldestTarget);
            }
        }
    }

    private static boolean hasRoomForOneMoreTarget(Mark mark, @Nullable UUID applierId) {
        return !limitsTargetsFor(mark, applierId)
                || limitedTargetsOldestFirst(mark, applierId).size() < mark.getMaxTargetsPerApplier();
    }

    private static LinkedHashSet<LivingEntity> limitedTargetsOldestFirst(Mark mark, @Nullable UUID applierId) {
        return LIMITED_TARGETS_OLDEST_FIRST_BY_APPLIER.getOrDefault(applierId, Map.of())
                .getOrDefault(mark, new LinkedHashSet<>());
    }

    private static void startTrackingLimitedTarget(ActiveMark activeMark, LivingEntity target) {
        UUID applierId = activeMark.getApplierIdOrNull();
        if (limitsTargetsFor(activeMark.getMark(), applierId)) {
            LIMITED_TARGETS_OLDEST_FIRST_BY_APPLIER
                    .computeIfAbsent(applierId, key -> new HashMap<>())
                    .computeIfAbsent(activeMark.getMark(), key -> new LinkedHashSet<>())
                    .add(target);
        }
    }

    private static void stopTrackingLimitedTarget(ActiveMark activeMark, LivingEntity target) {
        Map<Mark, LinkedHashSet<LivingEntity>> targetsByMark =
                LIMITED_TARGETS_OLDEST_FIRST_BY_APPLIER.get(activeMark.getApplierIdOrNull());
        if (targetsByMark == null) {
            return;
        }
        LinkedHashSet<LivingEntity> targets = targetsByMark.get(activeMark.getMark());
        if (targets == null) {
            return;
        }
        targets.remove(target);
        if (targets.isEmpty()) {
            targetsByMark.remove(activeMark.getMark());
        }
        if (targetsByMark.isEmpty()) {
            LIMITED_TARGETS_OLDEST_FIRST_BY_APPLIER.remove(activeMark.getApplierIdOrNull());
        }
    }

    private static float modifyIncomingDamageGuarded(LivingEntity target, ActiveMark activeMark,
                                                     DamageSource damageSource, float amount) {
        try {
            return activeMark.getMark().modifyIncomingDamage(target, activeMark, damageSource, amount);
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Mark {} threw in modifyIncomingDamage; leaving the damage unchanged",
                    activeMark.getMark().getId(), exception);
            return amount;
        }
    }

    private static void runHook(Mark mark, String hookName, Runnable hook) {
        try {
            hook.run();
        } catch (RuntimeException exception) {
            PlayerAbilities.LOGGER.error("Mark {} threw in {}; skipping it", mark.getId(), hookName, exception);
        }
    }
}
