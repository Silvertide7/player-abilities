package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;

public record SetPinnedPayload(ResourceLocation abilityId, int pinPosition) implements CustomPacketPayload {
    public static final int UNPIN = -1;
    public static final Type<SetPinnedPayload> TYPE = new Type<>(PlayerAbilities.id("set_pinned"));
    public static final StreamCodec<ByteBuf, SetPinnedPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, SetPinnedPayload::abilityId,
            ByteBufCodecs.VAR_INT, SetPinnedPayload::pinPosition,
            SetPinnedPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
