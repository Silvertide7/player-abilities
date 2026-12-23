package net.silvertide.player_abilities.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.silvertide.player_abilities.PlayerAbilities;

public record ShowMessagePayload(Component message, int colorRgb, int durationTicks) implements CustomPacketPayload {
    public static final Type<ShowMessagePayload> TYPE = new Type<>(PlayerAbilities.id("show_message"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShowMessagePayload> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.TRUSTED_STREAM_CODEC, ShowMessagePayload::message,
            ByteBufCodecs.INT, ShowMessagePayload::colorRgb,
            ByteBufCodecs.VAR_INT, ShowMessagePayload::durationTicks,
            ShowMessagePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
