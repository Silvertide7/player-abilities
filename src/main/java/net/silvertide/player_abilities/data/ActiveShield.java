package net.silvertide.player_abilities.data;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.silvertide.player_abilities.api.shield.Shield;
import net.silvertide.player_abilities.api.shield.ShieldAPI;
import net.silvertide.player_abilities.api.shield.ShieldInstance;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

public final class ActiveShield implements ShieldInstance {
    private static final float DEPLETED_BELOW_AMOUNT = 0.0001f;
    public static final Comparator<ActiveShield> DRAIN_ORDER = Comparator
            .comparingInt((ActiveShield activeShield) -> activeShield.getShield().getPriority())
            .reversed()
            .thenComparingLong(ActiveShield::ticksUntilExpiryWithInfiniteLast);

    private final Shield shield;
    @Nullable
    private UUID applierId;
    private int level;
    private float amount;
    private float maxAmount;
    private int totalTicks;
    private int remainingTicks;
    @Nullable
    private Object data;

    public ActiveShield(Shield shield, @Nullable UUID applierId, int level, float amount, float maxAmount,
                        int totalTicks, int remainingTicks) {
        this.shield = shield;
        this.applierId = applierId;
        this.level = level;
        this.amount = amount;
        this.maxAmount = maxAmount;
        this.totalTicks = totalTicks;
        this.remainingTicks = remainingTicks;
    }

    @Override
    public Shield getShield() {
        return shield;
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
    public float getAmount() {
        return amount;
    }

    @Override
    public float getMaxAmount() {
        return maxAmount;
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
        return remainingTicks == ShieldAPI.INFINITE_DURATION;
    }

    private long ticksUntilExpiryWithInfiniteLast() {
        return isInfinite() ? Long.MAX_VALUE : remainingTicks;
    }

    public float absorbUpTo(float damage) {
        float absorbed = Math.min(amount, damage);
        amount -= absorbed;
        return absorbed;
    }

    public boolean isDepleted() {
        return amount < DEPLETED_BELOW_AMOUNT;
    }

    public void refreshWithoutShorteningOrWeakening(@Nullable UUID refreshingApplierId, int refreshLevel,
                                                    float refreshAmount, int durationTicks) {
        if (refreshingApplierId != null) {
            applierId = refreshingApplierId;
        }
        level = Math.max(level, refreshLevel);
        amount = Math.max(amount, refreshAmount);
        maxAmount = Math.max(maxAmount, refreshAmount);
        if (isInfinite()) {
            return;
        }
        if (durationTicks == ShieldAPI.INFINITE_DURATION || durationTicks > remainingTicks) {
            totalTicks = durationTicks;
            remainingTicks = durationTicks;
        }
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
