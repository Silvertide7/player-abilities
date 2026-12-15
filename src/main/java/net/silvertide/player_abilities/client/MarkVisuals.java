package net.silvertide.player_abilities.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkVisibility;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.ActiveMark;
import net.silvertide.player_abilities.data.MarkData;
import org.joml.Matrix4f;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID, value = Dist.CLIENT)
public final class MarkVisuals {
    private static final Comparator<ActiveMark> HIGHEST_PRIORITY_FIRST =
            Comparator.comparingInt((ActiveMark activeMark) -> activeMark.getMark().getPriority()).reversed();
    private static final int AVERAGE_TICKS_BETWEEN_PARTICLES = 4;
    private static final float PARTICLE_SCALE = 0.6f;
    private static final double PARTICLE_HORIZONTAL_SPREAD = 0.6;
    private static final double MAX_STACK_PIP_RENDER_DISTANCE_SQUARED = 64.0 * 64.0;
    private static final double STACK_PIPS_HEIGHT_ABOVE_ENTITY = 0.3;
    private static final double STACK_PIPS_HEIGHT_ABOVE_ENTITY_WITH_NAME_TAG = 0.75;
    private static final float NAME_TAG_SCALE = 0.025f;
    private static final int LARGEST_MAX_STACKS_DRAWN_AS_PIPS = 10;
    private static final float PIP_SIZE = 4f;
    private static final float PIP_GAP = 2f;
    private static final float ROW_GAP = 2f;
    private static final int FILLED_PIP_ALPHA = 0xFF;
    private static final int EMPTY_PIP_ALPHA = 0x66;

    private MarkVisuals() {
    }

    public static int findVisibleOutlineColorRgb(Entity entity) {
        LocalPlayer viewer = Minecraft.getInstance().player;
        if (viewer == null || !entity.hasData(AbilityAttachments.MARK_DATA)) {
            return EntityOutlineColors.NO_OUTLINE_COLOR;
        }
        Mark highestPriorityVisibleMark = null;
        for (ActiveMark activeMark : entity.getData(AbilityAttachments.MARK_DATA).readOnlyView()) {
            Mark mark = activeMark.getMark();
            boolean outranksShownMark = highestPriorityVisibleMark == null
                    || mark.getPriority() > highestPriorityVisibleMark.getPriority();
            if (outranksShownMark && isVisibleTo(mark.getOutlineVisibility(), activeMark, viewer)) {
                highestPriorityVisibleMark = mark;
            }
        }
        return highestPriorityVisibleMark == null ? EntityOutlineColors.NO_OUTLINE_COLOR
                : highestPriorityVisibleMark.getColorRgb();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null || minecraft.isPaused()) {
            return;
        }
        for (Entity entity : level.entitiesForRendering()) {
            if (!entity.hasData(AbilityAttachments.MARK_DATA)) {
                continue;
            }
            MarkData markData = entity.getData(AbilityAttachments.MARK_DATA);
            markData.tickClient();
            for (ActiveMark activeMark : markData.readOnlyView()) {
                boolean emitsParticleThisTick = level.random.nextInt(AVERAGE_TICKS_BETWEEN_PARTICLES) == 0;
                if (emitsParticleThisTick
                        && isVisibleTo(activeMark.getMark().getParticleVisibility(), activeMark, minecraft.player)) {
                    level.addParticle(
                            new DustParticleOptions(Vec3.fromRGB24(activeMark.getMark().getColorRgb()).toVector3f(), PARTICLE_SCALE),
                            entity.getRandomX(PARTICLE_HORIZONTAL_SPREAD), entity.getRandomY(),
                            entity.getRandomZ(PARTICLE_HORIZONTAL_SPREAD), 0, 0, 0);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Post<?, ?> event) {
        Minecraft minecraft = Minecraft.getInstance();
        LivingEntity entity = event.getEntity();
        boolean isLocalPlayerInFirstPerson = entity == minecraft.player && minecraft.options.getCameraType().isFirstPerson();
        if (minecraft.player == null || isLocalPlayerInFirstPerson || !entity.hasData(AbilityAttachments.MARK_DATA)) {
            return;
        }
        if (minecraft.getEntityRenderDispatcher().distanceToSqr(entity) > MAX_STACK_PIP_RENDER_DISTANCE_SQUARED) {
            return;
        }
        boolean isHiddenFromViewer = entity.isInvisibleTo(minecraft.player)
                && findVisibleOutlineColorRgb(entity) == EntityOutlineColors.NO_OUTLINE_COLOR;
        if (isHiddenFromViewer) {
            return;
        }
        List<ActiveMark> stackRows = stackRowsHighestPriorityFirst(entity, minecraft.player);
        if (stackRows.isEmpty()) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        boolean mayShowNameTag = entity instanceof Player || entity.hasCustomName();
        poseStack.translate(0, entity.getBbHeight()
                + (mayShowNameTag ? STACK_PIPS_HEIGHT_ABOVE_ENTITY_WITH_NAME_TAG : STACK_PIPS_HEIGHT_ABOVE_ENTITY), 0);
        poseStack.mulPose(minecraft.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(NAME_TAG_SCALE, -NAME_TAG_SCALE, NAME_TAG_SCALE);
        Matrix4f pose = poseStack.last().pose();
        for (int rowIndex = 0; rowIndex < stackRows.size(); rowIndex++) {
            float rowBottom = -rowIndex * (PIP_SIZE + ROW_GAP);
            drawStackRow(pose, event.getMultiBufferSource(), minecraft.font, stackRows.get(rowIndex), rowBottom);
        }
        poseStack.popPose();
    }

    private static List<ActiveMark> stackRowsHighestPriorityFirst(LivingEntity entity, LocalPlayer viewer) {
        Map<Mark, ActiveMark> shownInstanceByMark = new LinkedHashMap<>();
        for (ActiveMark activeMark : entity.getData(AbilityAttachments.MARK_DATA).readOnlyView()) {
            if (activeMark.getMark().showsStacks()) {
                shownInstanceByMark.merge(activeMark.getMark(), activeMark,
                        (shown, candidate) -> isPreferredStackRow(candidate, shown, viewer) ? candidate : shown);
            }
        }
        return shownInstanceByMark.values().stream().sorted(HIGHEST_PRIORITY_FIRST).toList();
    }

    private static boolean isPreferredStackRow(ActiveMark candidate, ActiveMark shown, LocalPlayer viewer) {
        if (shown.isAppliedBy(viewer)) {
            return false;
        }
        return candidate.isAppliedBy(viewer) || candidate.getStacks() > shown.getStacks();
    }

    private static void drawStackRow(Matrix4f pose, MultiBufferSource bufferSource, Font font, ActiveMark activeMark,
                                     float rowBottom) {
        int colorRgb = activeMark.getMark().getColorRgb();
        int filledColor = FastColor.ARGB32.color(FILLED_PIP_ALPHA, colorRgb);
        int maxStacks = Math.max(1, activeMark.getMark().getMaxStacks());
        float rowTop = rowBottom - PIP_SIZE;
        if (maxStacks > LARGEST_MAX_STACKS_DRAWN_AS_PIPS) {
            String stackCount = "x" + activeMark.getStacks();
            float rowWidth = PIP_SIZE + PIP_GAP + font.width(stackCount);
            float rowLeft = -rowWidth / 2f;
            drawPip(pose, bufferSource, rowLeft, rowTop, filledColor);
            float textTop = rowBottom - font.lineHeight + 1;
            font.drawInBatch(stackCount, rowLeft + PIP_SIZE + PIP_GAP, textTop, filledColor, false, pose, bufferSource,
                    Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            return;
        }
        float rowWidth = maxStacks * PIP_SIZE + (maxStacks - 1) * PIP_GAP;
        int emptyColor = FastColor.ARGB32.color(EMPTY_PIP_ALPHA, colorRgb);
        for (int pipIndex = 0; pipIndex < maxStacks; pipIndex++) {
            float pipLeft = -rowWidth / 2f + pipIndex * (PIP_SIZE + PIP_GAP);
            drawPip(pose, bufferSource, pipLeft, rowTop, pipIndex < activeMark.getStacks() ? filledColor : emptyColor);
        }
    }

    private static void drawPip(Matrix4f pose, MultiBufferSource bufferSource, float left, float top, int colorArgb) {
        VertexConsumer vertexConsumer = bufferSource.getBuffer(RenderType.debugQuads());
        vertexConsumer.addVertex(pose, left, top, 0).setColor(colorArgb);
        vertexConsumer.addVertex(pose, left, top + PIP_SIZE, 0).setColor(colorArgb);
        vertexConsumer.addVertex(pose, left + PIP_SIZE, top + PIP_SIZE, 0).setColor(colorArgb);
        vertexConsumer.addVertex(pose, left + PIP_SIZE, top, 0).setColor(colorArgb);
    }

    private static boolean isVisibleTo(MarkVisibility visibility, ActiveMark activeMark, LocalPlayer viewer) {
        return visibility == MarkVisibility.EVERYONE
                || visibility == MarkVisibility.APPLIER_ONLY && activeMark.isAppliedBy(viewer);
    }
}
