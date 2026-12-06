package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.silvertide.player_abilities.PlayerAbilities;

public record ReleaseUsePayload() implements CustomPacketPayload {
    public static final ReleaseUsePayload INSTANCE = new ReleaseUsePayload();
    public static final Type<ReleaseUsePayload> TYPE = new Type<>(PlayerAbilities.id("release_use"));
    public static final StreamCodec<ByteBuf, ReleaseUsePayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
