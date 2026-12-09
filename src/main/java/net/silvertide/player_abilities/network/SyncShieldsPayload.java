package net.silvertide.player_abilities.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.PlayerAbilities;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record SyncShieldsPayload(List<SyncedShield> shields) implements CustomPacketPayload {
    public record SyncedShield(ResourceLocation shieldId, Optional<UUID> applierId, float amount, float maxAmount,
                               int remainingTicks) {
        public static final StreamCodec<ByteBuf, SyncedShield> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, SyncedShield::shieldId,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), SyncedShield::applierId,
                ByteBufCodecs.FLOAT, SyncedShield::amount,
                ByteBufCodecs.FLOAT, SyncedShield::maxAmount,
                ByteBufCodecs.INT, SyncedShield::remainingTicks,
                SyncedShield::new);
    }

    public static final Type<SyncShieldsPayload> TYPE = new Type<>(PlayerAbilities.id("sync_shields"));
    public static final StreamCodec<ByteBuf, SyncShieldsPayload> STREAM_CODEC = StreamCodec.composite(
            SyncedShield.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncShieldsPayload::shields,
            SyncShieldsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
