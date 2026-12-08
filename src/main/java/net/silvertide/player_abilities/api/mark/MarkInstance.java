package net.silvertide.player_abilities.api.mark;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public interface MarkInstance {
    Mark getMark();

    Optional<UUID> getApplierId();

    boolean isAppliedBy(@Nullable Entity entity);

    @Nullable
    LivingEntity getApplier(ServerLevel level);

    int getLevel();

    int getStacks();

    int getTotalTicks();

    int getRemainingTicks();

    boolean isInfinite();

    @Nullable
    Object getData();

    void setData(@Nullable Object data);
}
