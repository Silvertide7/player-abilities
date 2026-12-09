package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;

import java.util.List;

public record SyncAurasPayload(int ownerEntityId, List<SyncedAura> auras) implements CustomPacketPayload {
    public record SyncedAura(ResourceLocation auraId, int level, int remainingTicks) {
        public static final StreamCodec<ByteBuf, SyncedAura> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, SyncedAura::auraId,
                ByteBufCodecs.VAR_INT, SyncedAura::level,
                ByteBufCodecs.INT, SyncedAura::remainingTicks,
                SyncedAura::new);
    }

    public static final Type<SyncAurasPayload> TYPE = new Type<>(PlayerAbilities.id("sync_auras"));
    public static final StreamCodec<ByteBuf, SyncAurasPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncAurasPayload::ownerEntityId,
            SyncedAura.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncAurasPayload::auras,
            SyncAurasPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
