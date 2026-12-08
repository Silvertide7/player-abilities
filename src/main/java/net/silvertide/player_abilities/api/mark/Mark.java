package net.silvertide.player_abilities.api.mark;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

public abstract class Mark {
    public static final int UNLIMITED_TARGETS_PER_APPLIER = 0;
    public static final int STACK_DECAY_DISABLED = 0;

    private ResourceLocation cachedId;

    public ResourceLocation getId() {
        if (cachedId == null) {
            cachedId = MarkRegistry.MARKS.getKey(this);
        }
        return cachedId;
    }

    public int getColorRgb() {
        return 0xFFFFFF;
    }

    public MarkVisibility getOutlineVisibility() {
        return MarkVisibility.NONE;
    }

    public MarkVisibility getParticleVisibility() {
        return MarkVisibility.NONE;
    }

    public int getPriority() {
        return 0;
    }

    public MarkScope getScope() {
        return MarkScope.PER_APPLIER;
    }

    public int getMaxStacks() {
        return 1;
    }

    public boolean isConsumedAtMaxStacks() {
        return false;
    }

    public int getStackDecayIntervalTicks() {
        return STACK_DECAY_DISABLED;
    }

    public boolean showsStacks() {
        return false;
    }

    public int getMaxTargetsPerApplier() {
        return UNLIMITED_TARGETS_PER_APPLIER;
    }

    public void onApplied(LivingEntity target, MarkInstance instance) {
    }

    public void onTick(LivingEntity target, MarkInstance instance) {
    }

    public void onStacksChanged(LivingEntity target, MarkInstance instance, int previousStacks) {
    }

    public float modifyIncomingDamage(LivingEntity target, MarkInstance instance, DamageSource damageSource, float amount) {
        return amount;
    }

    public void onDamageTaken(LivingEntity target, MarkInstance instance, DamageSource damageSource, float amount) {
    }

    public void onDeath(LivingEntity target, MarkInstance instance, DamageSource damageSource) {
    }

    public void onEnded(LivingEntity target, MarkInstance instance, MarkEndReason reason) {
    }
}
