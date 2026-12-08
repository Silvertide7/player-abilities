package net.silvertide.player_abilities.data;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkAPI;
import net.silvertide.player_abilities.api.mark.MarkInstance;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

public final class ActiveMark implements MarkInstance {
    private final Mark mark;
    @Nullable
    private UUID applierId;
    private int level;
    private int stacks;
    private int totalTicks;
    private int remainingTicks;
    @Nullable
    private Object data;

    public ActiveMark(Mark mark, @Nullable UUID applierId, int level, int stacks, int totalTicks, int remainingTicks) {
        this.mark = mark;
        this.applierId = applierId;
        this.level = level;
        this.stacks = stacks;
        this.totalTicks = totalTicks;
        this.remainingTicks = remainingTicks;
    }

    @Override
    public Mark getMark() {
        return mark;
    }

    @Override
    public Optional<UUID> getApplierId() {
        return Optional.ofNullable(applierId);
    }

    @Nullable
    public UUID getApplierIdOrNull() {
        return applierId;
    }

    @Override
    public boolean isAppliedBy(@Nullable Entity entity) {
        return entity != null && entity.getUUID().equals(applierId);
    }

    @Override
    @Nullable
    public LivingEntity getApplier(ServerLevel serverLevel) {
        if (applierId == null) {
            return null;
        }
        if (serverLevel.getEntity(applierId) instanceof LivingEntity applierInSameLevel) {
            return applierInSameLevel;
        }
        return serverLevel.getServer().getPlayerList().getPlayer(applierId);
    }

    @Override
    public int getLevel() {
        return level;
    }

    @Override
    public int getStacks() {
        return stacks;
    }

    public void setStacks(int stacks) {
        this.stacks = stacks;
    }

    @Override
    public int getTotalTicks() {
        return totalTicks;
    }

    @Override
    public int getRemainingTicks() {
        return remainingTicks;
    }

    @Override
    public boolean isInfinite() {
        return remainingTicks == MarkAPI.INFINITE_DURATION;
    }

    public void refreshWithoutShorteningOrWeakening(@Nullable UUID refreshingApplierId, int refreshLevel, int durationTicks) {
        if (refreshingApplierId != null) {
            applierId = refreshingApplierId;
        }
        level = Math.max(level, refreshLevel);
        if (isInfinite()) {
            return;
        }
        if (durationTicks == MarkAPI.INFINITE_DURATION || durationTicks > remainingTicks) {
            totalTicks = durationTicks;
            remainingTicks = durationTicks;
        }
    }

    public void countDownToNextStackDecay(int stackDecayIntervalTicks) {
        remainingTicks = stackDecayIntervalTicks;
    }

    public boolean tickDownAndCheckExpired() {
        if (isInfinite()) {
            return false;
        }
        return --remainingTicks <= 0;
    }

    void tickDownOnClient() {
        if (remainingTicks > 1) {
            remainingTicks--;
        }
    }

    @Override
    @Nullable
    public Object getData() {
        return data;
    }

    @Override
    public void setData(@Nullable Object data) {
        this.data = data;
    }
}
