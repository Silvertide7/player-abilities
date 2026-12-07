package net.silvertide.player_abilities.data;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceColors;

import java.util.HashMap;
import java.util.Map;

public final class AbilityResourceState {
    private static final int FADE_TICKS = 4;

    private int value;
    private int level;
    private int maxValue;
    private int holdTicksRemaining;
    private int decayIntervalTicks;
    private int ticksSinceDecayStep;
    private int fadeTicks;
    private AbilityResourceColors colors;
    private final Map<ResourceLocation, Holder<Attribute>> appliedAttributeModifiers = new HashMap<>();

    public int getValue() {
        return value;
    }

    public int getLevel() {
        return level;
    }

    public int getMaxValue() {
        return maxValue;
    }

    public int getHoldTicksRemaining() {
        return holdTicksRemaining;
    }

    public int getDecayIntervalTicks() {
        return decayIntervalTicks;
    }

    public int getTicksSinceDecayStep() {
        return ticksSinceDecayStep;
    }

    public AbilityResourceColors getColors() {
        return colors;
    }

    public Map<ResourceLocation, Holder<Attribute>> getAppliedAttributeModifiers() {
        return appliedAttributeModifiers;
    }

    public void store(int newValue, int newLevel, AbilityResource resource) {
        value = newValue;
        level = newLevel;
        maxValue = resource.maxValue();
        decayIntervalTicks = resource.decayIntervalTicks();
        ticksSinceDecayStep = Math.min(ticksSinceDecayStep, Math.max(0, decayIntervalTicks - 1));
        holdTicksRemaining = decayIntervalTicks > 0 ? Math.min(holdTicksRemaining, resource.holdTicks()) : 0;
    }

    public void restartHold(AbilityResource resource) {
        holdTicksRemaining = resource.decayIntervalTicks() > 0 ? resource.holdTicks() : 0;
        ticksSinceDecayStep = 0;
    }

    public boolean tickDecayAndReportPointDue() {
        if (value <= 0 || decayIntervalTicks <= 0) {
            return false;
        }
        if (holdTicksRemaining > 0) {
            holdTicksRemaining--;
            return false;
        }
        if (++ticksSinceDecayStep < decayIntervalTicks) {
            return false;
        }
        ticksSinceDecayStep = 0;
        return true;
    }

    public void applySynced(AbilityResourceColors syncedColors, int syncedValue, int syncedMaxValue,
                            int syncedHoldTicksRemaining, int syncedDecayIntervalTicks,
                            int syncedTicksSinceDecayStep) {
        colors = syncedColors;
        value = syncedValue;
        maxValue = syncedMaxValue;
        holdTicksRemaining = syncedHoldTicksRemaining;
        decayIntervalTicks = syncedDecayIntervalTicks;
        ticksSinceDecayStep = syncedTicksSinceDecayStep;
    }

    public void applySyncedClear() {
        value = 0;
        holdTicksRemaining = 0;
        ticksSinceDecayStep = 0;
    }

    public void tickClientDisplay() {
        if (holdTicksRemaining > 0) {
            holdTicksRemaining--;
        } else if (value > 0 && ticksSinceDecayStep < decayIntervalTicks) {
            ticksSinceDecayStep++;
        }
        fadeTicks = value > 0 ? Math.min(FADE_TICKS, fadeTicks + 1) : fadeTicks - 1;
    }

    public boolean isFadedOut() {
        return value <= 0 && fadeTicks <= 0;
    }

    public float fadeAlpha() {
        return (float) fadeTicks / FADE_TICKS;
    }

    public float displayedValueWithDecayDrain() {
        if (value <= 0 || decayIntervalTicks <= 0) {
            return value;
        }
        return value - (float) ticksSinceDecayStep / decayIntervalTicks;
    }
}
