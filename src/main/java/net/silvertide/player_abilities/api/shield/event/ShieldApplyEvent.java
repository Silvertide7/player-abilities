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
    private final float amount;

    public ShieldApplyEvent(LivingEntity target, Shield shield, @Nullable LivingEntity applier, float amount) {
        super(target);
        this.shield = shield;
        this.applier = applier;
        this.amount = amount;
    }

    public Shield getShield() {
        return shield;
    }

    @Nullable
    public LivingEntity getApplier() {
        return applier;
    }

    public float getAmount() {
        return amount;
    }
}
