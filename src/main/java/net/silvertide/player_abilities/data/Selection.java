package net.silvertide.player_abilities.data;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

import java.util.Optional;

public sealed interface Selection {
    StreamCodec<FriendlyByteBuf, Selection> STREAM_CODEC = NeoForgeStreamCodecs.enumCodec(Kind.class)
            .dispatch(Selection::kind, kind -> switch (kind) {
                case ENTITY -> OfEntity.STREAM_CODEC;
                case BLOCK -> OfBlock.STREAM_CODEC;
                case GROUND -> OfGround.STREAM_CODEC;
            });

    Kind kind();

    int colorRgb();

    enum Kind {
        ENTITY,
        BLOCK,
        GROUND
    }

    record OfEntity(int entityId, Optional<Float> circleRadiusBlocks, int colorRgb, float opacity) implements Selection {
        private static final StreamCodec<FriendlyByteBuf, OfEntity> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, OfEntity::entityId,
                ByteBufCodecs.optional(ByteBufCodecs.FLOAT), OfEntity::circleRadiusBlocks,
                ByteBufCodecs.INT, OfEntity::colorRgb,
                ByteBufCodecs.FLOAT, OfEntity::opacity,
                OfEntity::new);

        @Override
        public Kind kind() {
            return Kind.ENTITY;
        }
    }

    record OfBlock(BlockPos blockPos, int colorRgb, float opacity) implements Selection {
        private static final StreamCodec<FriendlyByteBuf, OfBlock> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, OfBlock::blockPos,
                ByteBufCodecs.INT, OfBlock::colorRgb,
                ByteBufCodecs.FLOAT, OfBlock::opacity,
                OfBlock::new);

        @Override
        public Kind kind() {
            return Kind.BLOCK;
        }
    }

    record OfGround(Vec3 position, float radiusBlocks, int colorRgb, float opacity) implements Selection {
        private static final StreamCodec<FriendlyByteBuf, OfGround> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, ofGround -> ofGround.position().x,
                ByteBufCodecs.DOUBLE, ofGround -> ofGround.position().y,
                ByteBufCodecs.DOUBLE, ofGround -> ofGround.position().z,
                ByteBufCodecs.FLOAT, OfGround::radiusBlocks,
                ByteBufCodecs.INT, OfGround::colorRgb,
                ByteBufCodecs.FLOAT, OfGround::opacity,
                (x, y, z, radiusBlocks, colorRgb, opacity) -> new OfGround(new Vec3(x, y, z), radiusBlocks, colorRgb,
                        opacity));

        @Override
        public Kind kind() {
            return Kind.GROUND;
        }
    }
}
