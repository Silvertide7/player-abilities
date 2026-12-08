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

public record SyncMarksPayload(int markedEntityId, List<SyncedMark> marks) implements CustomPacketPayload {
    public record SyncedMark(ResourceLocation markId, Optional<UUID> applierId, int level, int stacks, int totalTicks,
                             int remainingTicks) {
        public static final StreamCodec<ByteBuf, SyncedMark> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, SyncedMark::markId,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), SyncedMark::applierId,
                ByteBufCodecs.VAR_INT, SyncedMark::level,
                ByteBufCodecs.VAR_INT, SyncedMark::stacks,
                ByteBufCodecs.INT, SyncedMark::totalTicks,
                ByteBufCodecs.INT, SyncedMark::remainingTicks,
                SyncedMark::new);
    }

    public static final Type<SyncMarksPayload> TYPE = new Type<>(PlayerAbilities.id("sync_marks"));
    public static final StreamCodec<ByteBuf, SyncMarksPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncMarksPayload::markedEntityId,
            SyncedMark.STREAM_CODEC.apply(ByteBufCodecs.list()), SyncMarksPayload::marks,
            SyncMarksPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
