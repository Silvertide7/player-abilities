package net.silvertide.player_abilities.data;

import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.api.aura.AuraInstance;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public final class ActiveAura implements AuraInstance {
    private final Aura aura;
    private final Set<LivingEntity> affectedEntities = new LinkedHashSet<>();
    private int level;
    private int totalTicks;
    private int remainingTicks;
    private int ticksUntilNextPulse;
    @Nullable
    private Object data;

    public ActiveAura(Aura aura, int level, int durationTicks) {
        this.aura = aura;
        this.level = level;
        this.totalTicks = durationTicks;
        this.remainingTicks = durationTicks;
    }

    @Override
    public Aura getAura() {
        return aura;
    }

    @Override
    public int getLevel() {
        return level;
    }

    @Override
    public int getTotalTicks() {
        return totalTicks;
    }

    @Override
    public int getRemainingTicks() {
        return remainingTicks;
    }

    @Override
    public boolean isInfinite() {
        return remainingTicks == AuraAPI.INFINITE_DURATION;
    }

    @Override
    public Set<LivingEntity> getAffectedEntities() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(affectedEntities));
    }

    public boolean startAffecting(LivingEntity entity) {
        return affectedEntities.add(entity);
    }

    public boolean stopAffecting(LivingEntity entity) {
        return affectedEntities.remove(entity);
    }

    public boolean refreshWithoutShorteningOrWeakeningAndCheckLevelRaised(int refreshLevel, int durationTicks) {
        boolean extendsDuration = !isInfinite()
                && (durationTicks == AuraAPI.INFINITE_DURATION || durationTicks > remainingTicks);
        if (extendsDuration) {
            totalTicks = durationTicks;
            remainingTicks = durationTicks;
        }
        boolean raisesLevel = refreshLevel > level;
        if (raisesLevel) {
            level = refreshLevel;
        }
        return raisesLevel;
    }

    void tickDownOnClient() {
        if (remainingTicks > 1) {
            remainingTicks--;
        }
    }

    public void tickDown() {
        if (!isInfinite()) {
            remainingTicks--;
        }
    }

    public boolean isExpired() {
        return !isInfinite() && remainingTicks <= 0;
    }

    public boolean countDownAndCheckPulseDue(int pulseIntervalTicks) {
        if (ticksUntilNextPulse > 0) {
            ticksUntilNextPulse--;
            return false;
        }
        ticksUntilNextPulse = pulseIntervalTicks - 1;
        return true;
    }

    @Override
    @Nullable
    public Object getData() {
        return data;
    }

    @Override
    public void setData(@Nullable Object data) {
        this.data = data;
    }
}
