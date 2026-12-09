package net.silvertide.player_abilities.dev;

import net.minecraft.world.effect.MobEffects;
import net.silvertide.player_abilities.api.EffectGrant;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraTargets;
import net.silvertide.player_abilities.api.aura.AuraVisibility;

import java.util.List;

public final class RallyingAura extends Aura {
    private static final double RADIUS_BLOCKS = 8;
    private static final int SPEED_LINGER_TICKS = 60;

    @Override
    public double getRadius(int level) {
        return RADIUS_BLOCKS;
    }

    @Override
    public AuraTargets getTargets() {
        return AuraTargets.NON_HOSTILE;
    }

    @Override
    public boolean affectsOwner() {
        return true;
    }

    @Override
    public List<EffectGrant> getEffectGrants(int level) {
        return List.of(new EffectGrant(MobEffects.MOVEMENT_SPEED, SPEED_LINGER_TICKS, 0));
    }

    @Override
    public int getColorRgb() {
        return 0x4CD964;
    }

    @Override
    public AuraVisibility getRingVisibility() {
        return AuraVisibility.EVERYONE;
    }
}
