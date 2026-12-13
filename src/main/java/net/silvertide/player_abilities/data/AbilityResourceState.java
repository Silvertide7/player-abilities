package net.silvertide.player_abilities.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;

import java.util.HashMap;
import java.util.Map;

public final class AbilityResourceState {
    public record SavedResource(int value, int level) {
        public static final Codec<SavedResource> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.POSITIVE_INT.fieldOf("value").forGetter(SavedResource::value),
                ExtraCodecs.POSITIVE_INT.fieldOf("level").forGetter(SavedResource::level)
        ).apply(instance, SavedResource::new));
    }

    private static final int FADE_TICKS = 4;

    private int value;
    private int level;
    private int maxValue;
    private int holdTicksRemaining;
    private int decayIntervalTicks;
    private int ticksSinceDecayStep;
    private int fadeTicks;
    private int ticksSinceLastSync;
    private boolean hidesWhenIdle;
    private AbilityResourcePersistence persistence = AbilityResourcePersistence.NONE;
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

    public static AbilityResourceState ofSaved(SavedResource saved) {
        AbilityResourceState state = new AbilityResourceState();
        state.value = saved.value();
        state.level = saved.level();
        state.persistence = AbilityResourcePersistence.LOGOUT;
        return state;
    }

    public SavedResource toSaved() {
        return new SavedResource(value, level);
    }

    public AbilityResourcePersistence getPersistence() {
        return persistence;
    }

    public void store(int newValue, int newLevel, AbilityResource resource) {
        value = newValue;
        level = newLevel;
        persistence = resource.persistence();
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
                            int syncedTicksSinceDecayStep, boolean syncedHidesWhenIdle) {
        hidesWhenIdle = syncedHidesWhenIdle;
        ticksSinceLastSync = 0;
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

    public void tickClientDisplay(int idleTicksBeforeHiding) {
        if (holdTicksRemaining > 0) {
            holdTicksRemaining--;
        } else if (value > 0 && ticksSinceDecayStep < decayIntervalTicks) {
            ticksSinceDecayStep++;
        }
        boolean isHiddenForBeingIdle = hidesWhenIdle && idleTicksBeforeHiding > 0
                && ticksSinceLastSync >= idleTicksBeforeHiding;
        if (!isHiddenForBeingIdle) {
            ticksSinceLastSync++;
        }
        fadeTicks = value > 0 && !isHiddenForBeingIdle ? Math.min(FADE_TICKS, fadeTicks + 1) : Math.max(0, fadeTicks - 1);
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
