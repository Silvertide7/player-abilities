package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import net.silvertide.player_abilities.PlayerAbilities;

public record SyncResourcePayload(ResourceLocation abilityId, int level, int value, int maxValue, int holdTicksRemaining,
                                  int decayIntervalTicks, int ticksSinceDecayStep) implements CustomPacketPayload {
    public static final Type<SyncResourcePayload> TYPE = new Type<>(PlayerAbilities.id("sync_resource"));
    public static final StreamCodec<ByteBuf, SyncResourcePayload> STREAM_CODEC = NeoForgeStreamCodecs.composite(
            ResourceLocation.STREAM_CODEC, SyncResourcePayload::abilityId,
            ByteBufCodecs.VAR_INT, SyncResourcePayload::level,
            ByteBufCodecs.VAR_INT, SyncResourcePayload::value,
            ByteBufCodecs.VAR_INT, SyncResourcePayload::maxValue,
            ByteBufCodecs.VAR_INT, SyncResourcePayload::holdTicksRemaining,
            ByteBufCodecs.VAR_INT, SyncResourcePayload::decayIntervalTicks,
            ByteBufCodecs.VAR_INT, SyncResourcePayload::ticksSinceDecayStep,
            SyncResourcePayload::new);

    public static SyncResourcePayload cleared(ResourceLocation abilityId) {
        return new SyncResourcePayload(abilityId, 0, 0, 0, 0, 0, 0);
    }

    public boolean isCleared() {
        return value <= 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
