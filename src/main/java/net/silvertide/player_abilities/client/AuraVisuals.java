package net.silvertide.player_abilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraVisibility;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveAura;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID, value = Dist.CLIENT)
public final class AuraVisuals {
    private static final double MAX_RING_RENDER_DISTANCE_BEYOND_RADIUS = 64;
    private static final float RING_HEIGHT = 0.35f;
    private static final float RING_LIFT_ABOVE_OWNER_FEET = 0.02f;
    private static final int RING_ALPHA_AT_BOTTOM = 0x40;
    private static final int RING_ALPHA_AT_TOP = 0x00;
    private static final double RING_SEGMENTS_PER_BLOCK_OF_RADIUS = 8;
    private static final int FEWEST_RING_SEGMENTS = 24;
    private static final int MOST_RING_SEGMENTS = 128;

    private AuraVisuals() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player != null && !minecraft.isPaused() && player.hasData(AbilityAttachments.AURA_DATA)) {
            player.getData(AbilityAttachments.AURA_DATA).tickClient();
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || minecraft.level == null
                || minecraft.player == null) {
            return;
        }
        Vec3 cameraPosition = event.getCamera().getPosition();
        MultiBufferSource.BufferSource bufferSource = minecraft.renderBuffers().bufferSource();
        PoseStack poseStack = event.getPoseStack();
        for (Player owner : minecraft.level.players()) {
            boolean isHiddenFromViewer = owner != minecraft.player && owner.isInvisibleTo(minecraft.player);
            if (!owner.hasData(AbilityAttachments.AURA_DATA) || owner.isSpectator() || isHiddenFromViewer) {
                continue;
            }
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(
                    !minecraft.level.tickRateManager().isEntityFrozen(owner));
            Vec3 ringCenter = owner.getPosition(partialTick).subtract(cameraPosition);
            poseStack.pushPose();
            poseStack.translate(ringCenter.x, ringCenter.y + RING_LIFT_ABOVE_OWNER_FEET, ringCenter.z);
            for (ActiveAura syncedAura : owner.getData(AbilityAttachments.AURA_DATA).view()) {
                Aura aura = syncedAura.getAura();
                float radius = (float) aura.getRadius(syncedAura.getLevel());
                boolean isRingShownToViewer = aura.getRingVisibility() == AuraVisibility.EVERYONE
                        || aura.getRingVisibility() == AuraVisibility.OWNER_ONLY && owner == minecraft.player;
                if (isRingShownToViewer && ringCenter.length() <= radius + MAX_RING_RENDER_DISTANCE_BEYOND_RADIUS) {
                    drawRing(poseStack.last().pose(), bufferSource.getBuffer(AuraRingRenderType.TRANSLUCENT_QUADS_WITHOUT_DEPTH_WRITE), radius,
                            aura.getColorRgb(), RING_ALPHA_AT_BOTTOM);
                }
            }
            poseStack.popPose();
        }
        bufferSource.endBatch(AuraRingRenderType.TRANSLUCENT_QUADS_WITHOUT_DEPTH_WRITE);
    }

    static int ringSegmentCount(float radius) {
        return Mth.clamp(Mth.ceil(radius * RING_SEGMENTS_PER_BLOCK_OF_RADIUS), FEWEST_RING_SEGMENTS, MOST_RING_SEGMENTS);
    }

    static void drawRing(Matrix4f pose, VertexConsumer vertexConsumer, float radius, int colorRgb, int alphaAtBottom) {
        int bottomColor = FastColor.ARGB32.color(alphaAtBottom, colorRgb);
        int topColor = FastColor.ARGB32.color(RING_ALPHA_AT_TOP, colorRgb);
        int segmentCount = ringSegmentCount(radius);
        for (int segmentIndex = 0; segmentIndex < segmentCount; segmentIndex++) {
            float startAngle = Mth.TWO_PI * segmentIndex / segmentCount;
            float endAngle = Mth.TWO_PI * (segmentIndex + 1) / segmentCount;
            float startX = Mth.cos(startAngle) * radius;
            float startZ = Mth.sin(startAngle) * radius;
            float endX = Mth.cos(endAngle) * radius;
            float endZ = Mth.sin(endAngle) * radius;
            vertexConsumer.addVertex(pose, startX, 0, startZ).setColor(bottomColor);
            vertexConsumer.addVertex(pose, startX, RING_HEIGHT, startZ).setColor(topColor);
            vertexConsumer.addVertex(pose, endX, RING_HEIGHT, endZ).setColor(topColor);
            vertexConsumer.addVertex(pose, endX, 0, endZ).setColor(bottomColor);
        }
    }
}
