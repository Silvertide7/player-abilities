package net.silvertide.player_abilities.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.ApiStatus;

import java.util.Optional;

public record Cooldown(int totalTicks, int remainingTicks, int chargeBalance, int maxCharges, int rechargeTicks) {
    public static final Cooldown CLEARED = new Cooldown(0, 0, 0, 1, 0);
    public static final Codec<Cooldown> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("total").forGetter(Cooldown::totalTicks),
            Codec.INT.fieldOf("remaining").forGetter(Cooldown::remainingTicks),
            Codec.INT.optionalFieldOf("charges", 0).forGetter(Cooldown::chargeBalance),
            Codec.INT.optionalFieldOf("max_charges", 1).forGetter(Cooldown::maxCharges),
            Codec.INT.optionalFieldOf("recharge").forGetter(cooldown -> Optional.of(cooldown.rechargeTicks()))
    ).apply(instance, (total, remaining, charges, maxCharges, recharge) ->
            new Cooldown(total, remaining, charges, maxCharges, recharge.orElse(total))));
    public static final StreamCodec<ByteBuf, Cooldown> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Cooldown::totalTicks,
            ByteBufCodecs.VAR_INT, Cooldown::remainingTicks,
            ByteBufCodecs.VAR_INT, Cooldown::chargeBalance,
            ByteBufCodecs.VAR_INT, Cooldown::maxCharges,
            ByteBufCodecs.VAR_INT, Cooldown::rechargeTicks,
            Cooldown::new);

    public static Cooldown full(int maxCharges) {
        return new Cooldown(0, 0, maxCharges, maxCharges, 0);
    }

    public static Cooldown lockedOut(int ticks, int maxCharges, int rechargeTicks) {
        return new Cooldown(ticks, ticks, 0, maxCharges, rechargeTicks);
    }

    public static Cooldown afterFirstChargeSpent(int rechargeTicks, int maxCharges) {
        return new Cooldown(rechargeTicks, rechargeTicks, maxCharges - 1, maxCharges, rechargeTicks);
    }

    public int availableCharges() {
        return Math.max(0, chargeBalance);
    }

    public boolean hasChargeAvailable() {
        return chargeBalance > 0;
    }

    public boolean isFull() {
        return chargeBalance >= maxCharges;
    }

    @ApiStatus.Internal
    public Cooldown decremented() {
        return new Cooldown(totalTicks, remainingTicks - 1, chargeBalance, maxCharges, rechargeTicks);
    }

    @ApiStatus.Internal
    public Cooldown reducedKeepingFinalTick(int ticks) {
        return new Cooldown(totalTicks, Math.max(1, remainingTicks - ticks), chargeBalance, maxCharges, rechargeTicks);
    }

    @ApiStatus.Internal
    public Cooldown withOneChargeSpent() {
        return new Cooldown(totalTicks, remainingTicks, chargeBalance - 1, maxCharges, rechargeTicks);
    }

    @ApiStatus.Internal
    public Cooldown withLimits(int currentMaxCharges, int currentRechargeTicks) {
        int balanceKeepingChargesStillOwed = Math.min(currentMaxCharges, chargeBalance + currentMaxCharges - maxCharges);
        return new Cooldown(totalTicks, remainingTicks, balanceKeepingChargesStillOwed, currentMaxCharges,
                currentRechargeTicks);
    }

    @ApiStatus.Internal
    public Cooldown withOneChargeRestoredAndTimerRestarted() {
        return new Cooldown(rechargeTicks, rechargeTicks, chargeBalance + 1, maxCharges, rechargeTicks);
    }

    @ApiStatus.Internal
    public Cooldown withChargesAdded(int amount) {
        return new Cooldown(totalTicks, remainingTicks, Math.min(maxCharges, chargeBalance + amount), maxCharges,
                rechargeTicks);
    }

    public boolean isExpired() {
        return remainingTicks <= 0;
    }
}
