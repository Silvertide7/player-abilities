package net.silvertide.player_abilities.api.shield;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public interface ShieldInstance {
    Shield getShield();

    Optional<UUID> getApplierId();

    boolean isAppliedBy(@Nullable Entity entity);

    @Nullable
    LivingEntity getApplier(ServerLevel level);

    int getLevel();

    float getAmount();

    float getMaxAmount();

    int getTotalTicks();

    int getRemainingTicks();

    boolean isInfinite();

    @Nullable
    Object getData();

    void setData(@Nullable Object data);
}
