package net.silvertide.player_abilities.api.aura;

import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.EffectGrant;

import java.util.List;

public abstract class Aura {
    public static final int DEFAULT_PULSE_INTERVAL_TICKS = 20;

    private ResourceLocation cachedId;
    private String cachedDescriptionId;

    public ResourceLocation getId() {
        if (cachedId == null) {
            cachedId = AuraRegistry.AURAS.getKey(this);
        }
        return cachedId;
    }

    public String getDescriptionId() {
        if (cachedDescriptionId == null) {
            cachedDescriptionId = Util.makeDescriptionId("aura", getId());
        }
        return cachedDescriptionId;
    }

    public abstract double getRadius(int level);

    public AuraTargets getTargets() {
        return AuraTargets.ALL;
    }

    public boolean affectsOwner() {
        return false;
    }

    public int getPulseIntervalTicks() {
        return DEFAULT_PULSE_INTERVAL_TICKS;
    }

    public List<EffectGrant> getEffectGrants(int level) {
        return List.of();
    }

    public int getColorRgb() {
        return 0xFFFFFF;
    }

    public AuraVisibility getRingVisibility() {
        return AuraVisibility.NONE;
    }

    public boolean showsOnHud() {
        return true;
    }

    public boolean canAffect(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
        return true;
    }

    public void onStarted(ServerPlayer owner, AuraInstance instance) {
    }

    public void onEntityEntered(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
    }

    public void onEntityLeft(ServerPlayer owner, AuraInstance instance, LivingEntity entity) {
    }

    public void onPulse(ServerPlayer owner, AuraInstance instance, List<LivingEntity> entitiesInRange) {
    }

    public void onEnded(ServerPlayer owner, AuraInstance instance, AuraEndReason reason) {
    }
}
