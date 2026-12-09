package net.silvertide.player_abilities.api.aura;

import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

public interface AuraInstance {
    Aura getAura();

    int getLevel();

    int getTotalTicks();

    int getRemainingTicks();

    boolean isInfinite();

    Set<LivingEntity> getAffectedEntities();

    @Nullable
    Object getData();

    void setData(@Nullable Object data);
}
