package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.ResourceBarSegment;

import java.util.List;

public record SyncResourcePayload(ResourceLocation abilityId, int level, int value, int maxValue, int holdTicksRemaining,
                                  int decayIntervalTicks, int ticksSinceDecayStep,
                                  List<ResourceBarSegment> barSegments) implements CustomPacketPayload {
    public static final Type<SyncResourcePayload> TYPE = new Type<>(PlayerAbilities.id("sync_resource"));
    private static final StreamCodec<ByteBuf, List<ResourceBarSegment>> BAR_SEGMENTS_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ResourceBarSegment::colorArgb,
            ByteBufCodecs.VAR_INT, ResourceBarSegment::amount,
            ResourceBarSegment::new).apply(ByteBufCodecs.list(ResourceBarSegment.MOST_SEGMENTS_PER_BAR));
    public static final StreamCodec<ByteBuf, SyncResourcePayload> STREAM_CODEC =
            StreamCodec.of(SyncResourcePayload::write, SyncResourcePayload::read);

    public static SyncResourcePayload cleared(ResourceLocation abilityId) {
        return new SyncResourcePayload(abilityId, 0, 0, 0, 0, 0, 0, List.of());
    }

    public static SyncResourcePayload shownEmpty(ResourceLocation abilityId, int level, int maxValue) {
        return new SyncResourcePayload(abilityId, level, 0, maxValue, 0, 0, 0, List.of());
    }

    public boolean isCleared() {
        return value <= 0 && maxValue <= 0;
    }

    private static void write(ByteBuf buffer, SyncResourcePayload payload) {
        ResourceLocation.STREAM_CODEC.encode(buffer, payload.abilityId);
        VarInt.write(buffer, payload.level);
        VarInt.write(buffer, payload.value);
        VarInt.write(buffer, payload.maxValue);
        VarInt.write(buffer, payload.holdTicksRemaining);
        VarInt.write(buffer, payload.decayIntervalTicks);
        VarInt.write(buffer, payload.ticksSinceDecayStep);
        BAR_SEGMENTS_CODEC.encode(buffer, payload.barSegments);
    }

    private static SyncResourcePayload read(ByteBuf buffer) {
        return new SyncResourcePayload(ResourceLocation.STREAM_CODEC.decode(buffer), VarInt.read(buffer),
                VarInt.read(buffer), VarInt.read(buffer), VarInt.read(buffer), VarInt.read(buffer), VarInt.read(buffer),
                BAR_SEGMENTS_CODEC.decode(buffer));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
