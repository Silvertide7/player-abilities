package net.silvertide.player_abilities.data;

import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceColors;

public final class AbilityResourceState {
    private static final int FADE_TICKS = 4;

    private int value;
    private int level;
    private int maxValue;
    private int holdTicksRemaining;
    private int holdTicksTotal;
    private int decayIntervalTicks;
    private int ticksSinceDecayStep;
    private int fadeTicks;
    private AbilityResourceColors colors;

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

    public int getHoldTicksTotal() {
        return holdTicksTotal;
    }

    public AbilityResourceColors getColors() {
        return colors;
    }

    public void store(int newValue, int newLevel, AbilityResource resource) {
        value = newValue;
        level = newLevel;
        maxValue = resource.maxValue();
        decayIntervalTicks = resource.decayIntervalTicks();
        if (decayIntervalTicks == 0) {
            holdTicksRemaining = 0;
            holdTicksTotal = 0;
        }
    }

    public void restartHold(AbilityResource resource) {
        holdTicksRemaining = resource.decayIntervalTicks() > 0 ? resource.holdTicks() : 0;
        holdTicksTotal = holdTicksRemaining;
        ticksSinceDecayStep = 0;
    }

    public boolean tickDecayAndReportPointDue() {
        if (value <= 0 || decayIntervalTicks <= 0) {
            return false;
        }
        if (holdTicksRemaining > 0) {
            if (--holdTicksRemaining > 0) {
                return false;
            }
        } else if (++ticksSinceDecayStep < decayIntervalTicks) {
            return false;
        }
        holdTicksTotal = 0;
        ticksSinceDecayStep = 0;
        return true;
    }

    public void applySynced(AbilityResourceColors syncedColors, int syncedValue, int syncedMaxValue,
                            int syncedHoldTicksRemaining, int syncedHoldTicksTotal) {
        colors = syncedColors;
        value = syncedValue;
        maxValue = syncedMaxValue;
        holdTicksRemaining = syncedHoldTicksRemaining;
        holdTicksTotal = syncedHoldTicksTotal;
    }

    public void applySyncedClear() {
        value = 0;
        holdTicksRemaining = 0;
        holdTicksTotal = 0;
    }

    public void tickClientDisplay() {
        if (holdTicksRemaining > 0) {
            holdTicksRemaining--;
        }
        fadeTicks = value > 0 ? Math.min(FADE_TICKS, fadeTicks + 1) : fadeTicks - 1;
    }

    public boolean isFadedOut() {
        return value <= 0 && fadeTicks <= 0;
    }

    public float fadeAlpha() {
        return (float) fadeTicks / FADE_TICKS;
    }

    public float displayedValueWithHoldDrain() {
        if (value <= 0 || holdTicksTotal <= 0) {
            return value;
        }
        return value - 1 + (float) holdTicksRemaining / holdTicksTotal;
    }
}
