package net.silvertide.player_abilities.api.shield;

import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.mark.MarkScope;

public abstract class Shield {
    private ResourceLocation cachedId;
    private String cachedDescriptionId;

    public ResourceLocation getId() {
        if (cachedId == null) {
            cachedId = ShieldRegistry.SHIELDS.getKey(this);
        }
        return cachedId;
    }

    public String getDescriptionId() {
        if (cachedDescriptionId == null) {
            cachedDescriptionId = Util.makeDescriptionId("shield", getId());
        }
        return cachedDescriptionId;
    }

    public int getColorRgb() {
        return 0x7FD4FF;
    }

    public int getPriority() {
        return 0;
    }

    public MarkScope getScope() {
        return MarkScope.PER_APPLIER;
    }

    public boolean showsOnHud() {
        return true;
    }

    public boolean canAbsorb(LivingEntity target, ShieldInstance instance, DamageSource damageSource) {
        return !damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    public void onApplied(LivingEntity target, ShieldInstance instance) {
    }

    public void onAbsorbed(LivingEntity target, ShieldInstance instance, DamageSource damageSource,
                           float absorbedAmount) {
    }

    public void onEnded(LivingEntity target, ShieldInstance instance, ShieldEndReason reason) {
    }
}
