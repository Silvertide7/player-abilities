package net.silvertide.player_abilities.api.shield.event;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.silvertide.player_abilities.api.shield.Shield;
import org.jetbrains.annotations.Nullable;

public class ShieldApplyEvent extends LivingEvent implements ICancellableEvent {
    private final Shield shield;
    @Nullable
    private final LivingEntity applier;
    private final boolean isRefresh;
    private float amount;
    private int durationTicks;
    private int level;

    public ShieldApplyEvent(LivingEntity target, Shield shield, @Nullable LivingEntity applier, boolean isRefresh,
                            float amount, int durationTicks, int level) {
        super(target);
        this.shield = shield;
        this.applier = applier;
        this.isRefresh = isRefresh;
        this.amount = amount;
        this.durationTicks = durationTicks;
        this.level = level;
    }

    public Shield getShield() {
        return shield;
    }

    @Nullable
    public LivingEntity getApplier() {
        return applier;
    }

    public boolean isRefresh() {
        return isRefresh;
    }

    public float getAmount() {
        return amount;
    }

    public void setAmount(float amount) {
        this.amount = amount;
    }

    public int getDurationTicks() {
        return durationTicks;
    }

    public void setDurationTicks(int durationTicks) {
        this.durationTicks = durationTicks;
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }
}
