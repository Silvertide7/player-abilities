package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;

import java.util.List;

public record SyncIndicatorsPayload(List<ResourceLocation> shownAbilityIds) implements CustomPacketPayload {
    public static final Type<SyncIndicatorsPayload> TYPE = new Type<>(PlayerAbilities.id("sync_indicators"));
    public static final StreamCodec<ByteBuf, SyncIndicatorsPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncIndicatorsPayload::shownAbilityIds,
            SyncIndicatorsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
