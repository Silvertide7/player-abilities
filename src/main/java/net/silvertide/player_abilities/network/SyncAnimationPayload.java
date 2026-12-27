package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;

import java.util.Optional;

public record SyncAnimationPayload(int playerEntityId, Optional<ResourceLocation> animationId) implements CustomPacketPayload {
    public static final Type<SyncAnimationPayload> TYPE = new Type<>(PlayerAbilities.id("sync_animation"));
    public static final StreamCodec<ByteBuf, SyncAnimationPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncAnimationPayload::playerEntityId,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), SyncAnimationPayload::animationId,
            SyncAnimationPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
