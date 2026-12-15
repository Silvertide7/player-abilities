package net.silvertide.player_abilities.api.selection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.Selection;
import net.silvertide.player_abilities.data.SelectionData;
import net.silvertide.player_abilities.network.SyncSelectionsPayload;
import org.jetbrains.annotations.ApiStatus;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public final class SelectionAPI {
    public static final int INFINITE_DURATION = -1;
    public static final float DEFAULT_CIRCLE_OPACITY = 0.22f;
    public static final float DEFAULT_BLOCK_OUTLINE_OPACITY = 1f;

    private static final double DISTANCE_STEPPED_OUT_FROM_A_HIT_WALL_BLOCKS = 0.05;
    private static final double DEEPEST_DROP_FROM_A_HIT_WALL_TO_GROUND_BLOCKS = 8;

    private SelectionAPI() {
    }

    public static Optional<Entity> findEntity(Player player, double rangeBlocks, Predicate<Entity> filter) {
        Vec3 eyePosition = player.getEyePosition();
        Vec3 endOfUnobstructedLook = clipFromEyes(player, rangeBlocks, ClipContext.Block.COLLIDER).getLocation();
        AABB searchBox = player.getBoundingBox().expandTowards(endOfUnobstructedLook.subtract(eyePosition)).inflate(1);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(player, eyePosition, endOfUnobstructedLook,
                searchBox,
                filter.and(entity -> entity.isPickable() && !entity.isSpectator() && !entity.isInvisibleTo(player)),
                eyePosition.distanceToSqr(endOfUnobstructedLook));
        return Optional.ofNullable(entityHit).map(EntityHitResult::getEntity);
    }

    public static Optional<LivingEntity> findLivingEntity(Player player, double rangeBlocks) {
        return findEntity(player, rangeBlocks, entity -> entity instanceof LivingEntity && entity.isAlive())
                .map(LivingEntity.class::cast);
    }

    public static Optional<BlockPos> findBlock(Player player, double rangeBlocks) {
        BlockHitResult blockHit = clipFromEyes(player, rangeBlocks, ClipContext.Block.OUTLINE);
        return blockHit.getType() == HitResult.Type.BLOCK ? Optional.of(blockHit.getBlockPos().immutable()) : Optional.empty();
    }

    public static Optional<Vec3> findGround(Player player, double rangeBlocks) {
        BlockHitResult blockHit = clipFromEyes(player, rangeBlocks, ClipContext.Block.COLLIDER);
        if (blockHit.getType() != HitResult.Type.BLOCK) {
            return Optional.empty();
        }
        if (blockHit.getDirection() == Direction.UP) {
            return Optional.of(blockHit.getLocation());
        }
        Vec3 besideHitFace = blockHit.getLocation().add(Vec3.atLowerCornerOf(blockHit.getDirection().getNormal())
                .scale(DISTANCE_STEPPED_OUT_FROM_A_HIT_WALL_BLOCKS));
        BlockHitResult groundBelowHit = player.level().clip(new ClipContext(besideHitFace,
                besideHitFace.subtract(0, DEEPEST_DROP_FROM_A_HIT_WALL_TO_GROUND_BLOCKS, 0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return groundBelowHit.getType() == HitResult.Type.BLOCK
                ? Optional.of(groundBelowHit.getLocation())
                : Optional.empty();
    }

    public static boolean selectEntity(ServerPlayer player, ResourceLocation key, Entity target, int colorRgb,
                                       int durationTicks) {
        return selectEntity(player, key, target, colorRgb, DEFAULT_CIRCLE_OPACITY, durationTicks);
    }

    public static boolean selectEntity(ServerPlayer player, ResourceLocation key, Entity target, int colorRgb,
                                       float circleOpacity, int durationTicks) {
        return selectEntity(player, key, target, Optional.empty(), colorRgb, circleOpacity, durationTicks);
    }

    public static boolean selectEntity(ServerPlayer player, ResourceLocation key, Entity target, float circleRadiusBlocks,
                                       int colorRgb, int durationTicks) {
        return selectEntity(player, key, target, circleRadiusBlocks, colorRgb, DEFAULT_CIRCLE_OPACITY, durationTicks);
    }

    public static boolean selectEntity(ServerPlayer player, ResourceLocation key, Entity target, float circleRadiusBlocks,
                                       int colorRgb, float circleOpacity, int durationTicks) {
        return isUsableRadius(circleRadiusBlocks) && selectEntity(player, key, target, Optional.of(circleRadiusBlocks),
                colorRgb, circleOpacity, durationTicks);
    }

    private static boolean selectEntity(ServerPlayer player, ResourceLocation key, Entity target,
                                        Optional<Float> circleRadiusBlocks, int colorRgb, float circleOpacity,
                                        int durationTicks) {
        return isSelectableEntity(player, target) && isUsableOpacity(circleOpacity) && select(player, key,
                new Selection.OfEntity(target.getId(), circleRadiusBlocks, colorRgb, circleOpacity), durationTicks);
    }

    private static boolean isUsableRadius(float radiusBlocks) {
        return Float.isFinite(radiusBlocks) && radiusBlocks > 0;
    }

    private static boolean isUsableOpacity(float opacity) {
        return opacity >= 0 && opacity <= 1;
    }

    public static boolean selectBlock(ServerPlayer player, ResourceLocation key, BlockPos blockPos, int colorRgb,
                                      int durationTicks) {
        return selectBlock(player, key, blockPos, colorRgb, DEFAULT_BLOCK_OUTLINE_OPACITY, durationTicks);
    }

    public static boolean selectBlock(ServerPlayer player, ResourceLocation key, BlockPos blockPos, int colorRgb,
                                      float outlineOpacity, int durationTicks) {
        return isUsableOpacity(outlineOpacity) && select(player, key,
                new Selection.OfBlock(blockPos.immutable(), colorRgb, outlineOpacity), durationTicks);
    }

    public static boolean selectGround(ServerPlayer player, ResourceLocation key, Vec3 groundPosition, float radiusBlocks,
                                       int colorRgb, int durationTicks) {
        return selectGround(player, key, groundPosition, radiusBlocks, colorRgb, DEFAULT_CIRCLE_OPACITY, durationTicks);
    }

    public static boolean selectGround(ServerPlayer player, ResourceLocation key, Vec3 groundPosition, float radiusBlocks,
                                       int colorRgb, float circleOpacity, int durationTicks) {
        return isUsableRadius(radiusBlocks) && isUsableOpacity(circleOpacity) && select(player, key,
                new Selection.OfGround(groundPosition, radiusBlocks, colorRgb, circleOpacity), durationTicks);
    }

    public static Optional<Entity> getSelectedEntity(ServerPlayer player, ResourceLocation key) {
        return findSelection(player, key, Selection.OfEntity.class)
                .map(selection -> player.level().getEntity(selection.entityId()))
                .filter(Entity::isAlive);
    }

    public static Optional<BlockPos> getSelectedBlock(ServerPlayer player, ResourceLocation key) {
        return findSelection(player, key, Selection.OfBlock.class).map(Selection.OfBlock::blockPos);
    }

    public static Optional<Vec3> getSelectedGround(ServerPlayer player, ResourceLocation key) {
        return findSelection(player, key, Selection.OfGround.class).map(Selection.OfGround::position);
    }

    public static boolean hasSelection(ServerPlayer player, ResourceLocation key) {
        return player.getExistingData(AbilityAttachments.SELECTION_DATA)
                .map(selectionData -> selectionData.get(key) != null)
                .orElse(false);
    }

    public static boolean clear(ServerPlayer player, ResourceLocation key) {
        Optional<SelectionData> selectionData = player.getExistingData(AbilityAttachments.SELECTION_DATA);
        if (selectionData.isEmpty() || !selectionData.get().remove(key)) {
            return false;
        }
        syncAndDropDataIfEmpty(player, selectionData.get());
        return true;
    }

    public static void clearAll(ServerPlayer player) {
        if (player.hasData(AbilityAttachments.SELECTION_DATA)) {
            player.removeData(AbilityAttachments.SELECTION_DATA);
            PacketDistributor.sendToPlayer(player, new SyncSelectionsPayload(List.of()));
        }
    }

    @ApiStatus.Internal
    public static void serverTick(ServerPlayer player) {
        Optional<SelectionData> selectionData = player.getExistingData(AbilityAttachments.SELECTION_DATA);
        if (selectionData.isEmpty()) {
            return;
        }
        long gameTime = player.level().getGameTime();
        boolean removedAny = selectionData.get().removeIf((selection, expiryGameTime) -> expiryGameTime <= gameTime
                || selection instanceof Selection.OfEntity ofEntity
                && !isSelectableEntity(player, player.level().getEntity(ofEntity.entityId())));
        if (removedAny) {
            syncAndDropDataIfEmpty(player, selectionData.get());
        }
    }

    private static boolean select(ServerPlayer player, ResourceLocation key, Selection selection, int durationTicks) {
        boolean hasValidDuration = durationTicks > 0 || durationTicks == INFINITE_DURATION;
        if (!hasValidDuration || !player.isAlive()) {
            return false;
        }
        long expiryGameTime = durationTicks == INFINITE_DURATION
                ? Long.MAX_VALUE
                : player.level().getGameTime() + durationTicks;
        SelectionData selectionData = player.getData(AbilityAttachments.SELECTION_DATA);
        if (selectionData.putAndCheckSelectionChanged(key, selection, expiryGameTime)) {
            PacketDistributor.sendToPlayer(player, new SyncSelectionsPayload(selectionData.selections()));
        }
        return true;
    }

    private static <S extends Selection> Optional<S> findSelection(ServerPlayer player, ResourceLocation key,
                                                                   Class<S> selectionType) {
        return player.getExistingData(AbilityAttachments.SELECTION_DATA)
                .map(selectionData -> selectionData.get(key))
                .filter(selectionType::isInstance)
                .map(selectionType::cast);
    }

    private static boolean isSelectableEntity(ServerPlayer player, Entity target) {
        return target != null && target.isAlive() && target.level() == player.level();
    }

    private static void syncAndDropDataIfEmpty(ServerPlayer player, SelectionData selectionData) {
        PacketDistributor.sendToPlayer(player, new SyncSelectionsPayload(selectionData.selections()));
        if (selectionData.isEmpty()) {
            player.removeData(AbilityAttachments.SELECTION_DATA);
        }
    }

    private static BlockHitResult clipFromEyes(Player player, double rangeBlocks, ClipContext.Block blockShapes) {
        Vec3 eyePosition = player.getEyePosition();
        Vec3 endOfLook = eyePosition.add(player.getLookAngle().scale(rangeBlocks));
        return player.level().clip(new ClipContext(eyePosition, endOfLook, blockShapes, ClipContext.Fluid.NONE, player));
    }
}
