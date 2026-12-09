package net.silvertide.player_abilities.dev;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.api.aura.AuraInstance;

import java.util.List;

public final class SelfRefreshingAura extends Aura {
    private static final double RADIUS_BLOCKS = 1;

    @Override
    public double getRadius(int level) {
        return RADIUS_BLOCKS;
    }

    @Override
    public void onPulse(ServerPlayer owner, AuraInstance instance, List<LivingEntity> entitiesInRange) {
        AuraAPI.start(owner, this, getPulseIntervalTicks(), instance.getLevel());
    }
}
