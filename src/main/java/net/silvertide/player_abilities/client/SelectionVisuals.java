package net.silvertide.player_abilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.data.Selection;
import org.joml.Matrix4f;

import java.util.Collection;
import java.util.List;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID, value = Dist.CLIENT)
public final class SelectionVisuals {
    private static final float RING_LIFT_ABOVE_GROUND = 0.02f;
    private static final float ENTITY_RING_MARGIN_AROUND_HITBOX = 0.25f;
    private static final float WALL_BASE_ALPHA_PER_FILL_ALPHA = 64f / 56f;
    private static final double BLOCK_OUTLINE_INFLATION = 0.003;
    private static final AABB FULL_BLOCK = new AABB(0, 0, 0, 1, 1, 1);

    private static List<Selection> syncedSelections = List.of();

    private SelectionVisuals() {
    }

    public static void replaceSynced(Collection<Selection> selections) {
        syncedSelections = List.copyOf(selections);
    }

    public static int findSelectedEntityColorRgb(Entity entity) {
        if (syncedSelections.isEmpty()) {
            return EntityOutlineColors.NO_OUTLINE_COLOR;
        }
        for (Selection selection : syncedSelections) {
            if (selection instanceof Selection.OfEntity ofEntity && ofEntity.entityId() == entity.getId()) {
                return ofEntity.colorRgb();
            }
        }
        return EntityOutlineColors.NO_OUTLINE_COLOR;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        syncedSelections = List.of();
    }

    @SubscribeEvent
    public static void onLocalPlayerReplaced(ClientPlayerNetworkEvent.Clone event) {
        syncedSelections = List.of();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null
                || syncedSelections.isEmpty()) {
            return;
        }
        Vec3 cameraPosition = event.getCamera().getPosition();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        PoseStack poseStack = event.getPoseStack();
        for (Selection selection : syncedSelections) {
            if (selection instanceof Selection.OfEntity ofEntity) {
                drawCircleAtEntityFeet(poseStack, bufferSource, level, ofEntity, cameraPosition,
                        event.getPartialTick());
            } else if (selection instanceof Selection.OfGround ofGround) {
                drawGroundCircle(poseStack, bufferSource, ofGround.position().subtract(cameraPosition),
                        ofGround.radiusBlocks(), ofGround.colorRgb(), ofGround.opacity());
            }
        }
        bufferSource.endBatch(AuraRingRenderType.TRANSLUCENT_QUADS_WITHOUT_DEPTH_WRITE);
        for (Selection selection : syncedSelections) {
            if (selection instanceof Selection.OfBlock ofBlock) {
                drawBlockOutline(poseStack, bufferSource, level, ofBlock, cameraPosition);
            }
        }
        bufferSource.endBatch(SelectionOutlineRenderType.LINES_DRAWN_TO_THE_BOUND_RENDER_TARGET);
    }

    private static void drawCircleAtEntityFeet(PoseStack poseStack, MultiBufferSource bufferSource, ClientLevel level,
                                               Selection.OfEntity ofEntity, Vec3 cameraPosition,
                                               DeltaTracker deltaTracker) {
        Entity entity = level.getEntity(ofEntity.entityId());
        if (entity == null) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(!level.tickRateManager().isEntityFrozen(entity));
        drawGroundCircle(poseStack, bufferSource, entity.getPosition(partialTick).subtract(cameraPosition),
                ofEntity.circleRadiusBlocks().orElse(entity.getBbWidth() / 2 + ENTITY_RING_MARGIN_AROUND_HITBOX),
                ofEntity.colorRgb(), ofEntity.opacity());
    }

    private static void drawBlockOutline(PoseStack poseStack, MultiBufferSource bufferSource, ClientLevel level,
                                         Selection.OfBlock ofBlock, Vec3 cameraPosition) {
        VoxelShape shape = level.getBlockState(ofBlock.blockPos()).getShape(level, ofBlock.blockPos());
        AABB outlineFromCamera = (shape.isEmpty() ? FULL_BLOCK : shape.bounds())
                .move(ofBlock.blockPos())
                .move(cameraPosition.reverse())
                .inflate(BLOCK_OUTLINE_INFLATION);
        int colorRgb = ofBlock.colorRgb();
        LevelRenderer.renderLineBox(poseStack,
                bufferSource.getBuffer(SelectionOutlineRenderType.LINES_DRAWN_TO_THE_BOUND_RENDER_TARGET),
                outlineFromCamera, FastColor.ARGB32.red(colorRgb) / 255f, FastColor.ARGB32.green(colorRgb) / 255f,
                FastColor.ARGB32.blue(colorRgb) / 255f, ofBlock.opacity());
    }

    private static void drawGroundCircle(PoseStack poseStack, MultiBufferSource bufferSource, Vec3 centerFromCamera,
                                         float radius, int colorRgb, float opacity) {
        poseStack.pushPose();
        poseStack.translate(centerFromCamera.x, centerFromCamera.y + RING_LIFT_ABOVE_GROUND, centerFromCamera.z);
        Matrix4f pose = poseStack.last().pose();
        VertexConsumer vertexConsumer = bufferSource.getBuffer(AuraRingRenderType.TRANSLUCENT_QUADS_WITHOUT_DEPTH_WRITE);
        int fillAlpha = Math.round(opacity * 255);
        int wallBaseAlpha = Math.min(255, Math.round(fillAlpha * WALL_BASE_ALPHA_PER_FILL_ALPHA));
        AuraVisuals.drawRing(pose, vertexConsumer, radius, colorRgb, wallBaseAlpha);
        int discColor = FastColor.ARGB32.color(fillAlpha, colorRgb);
        int segmentCount = AuraVisuals.ringSegmentCount(radius);
        for (int segmentIndex = 0; segmentIndex < segmentCount; segmentIndex++) {
            float startAngle = Mth.TWO_PI * segmentIndex / segmentCount;
            float endAngle = Mth.TWO_PI * (segmentIndex + 1) / segmentCount;
            vertexConsumer.addVertex(pose, 0, 0, 0).setColor(discColor);
            vertexConsumer.addVertex(pose, Mth.cos(startAngle) * radius, 0, Mth.sin(startAngle) * radius).setColor(discColor);
            vertexConsumer.addVertex(pose, Mth.cos(endAngle) * radius, 0, Mth.sin(endAngle) * radius).setColor(discColor);
            vertexConsumer.addVertex(pose, 0, 0, 0).setColor(discColor);
        }
        poseStack.popPose();
    }
}
