package net.silvertide.player_abilities.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.data.Selection;

import java.util.List;

public record SyncSelectionsPayload(List<Selection> selections) implements CustomPacketPayload {
    public static final Type<SyncSelectionsPayload> TYPE = new Type<>(PlayerAbilities.id("sync_selections"));
    public static final StreamCodec<FriendlyByteBuf, SyncSelectionsPayload> STREAM_CODEC = StreamCodec.composite(
            Selection.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncSelectionsPayload::selections,
            SyncSelectionsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
