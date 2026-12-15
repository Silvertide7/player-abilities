package net.silvertide.player_abilities.client;

import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityResourceColors;
import net.silvertide.player_abilities.api.ResourceBarSegment;
import net.silvertide.player_abilities.config.AbilityClientConfig;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityResourceState;

import java.util.List;
import java.util.SequencedMap;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID, value = Dist.CLIENT)
public final class AbilityResourceHudOverlay implements LayeredDraw.Layer {
    private static final int MAX_RESOURCES_SHOWN = 3;
    private static final int OFFSET_BELOW_CROSSHAIR = 10;
    private static final int OFFSET_BELOW_CROSSHAIR_ATTACK_INDICATOR = 27;
    private static final int VANILLA_ITEM_NAME_HEIGHT_ABOVE_SCREEN_BOTTOM = 59;
    private static final int GAP_ABOVE_ITEM_NAME = 3;
    private static final int GAP_BETWEEN_RESOURCES = 2;
    private static final int LARGEST_MAX_DRAWN_AS_PIPS = 12;
    private static final int PIP_WIDTH = 3;
    private static final int PIP_HEIGHT = 2;
    private static final int PIP_GAP = 1;
    private static final int BAR_WIDTH = 41;
    private static final int BAR_HEIGHT = 3;
    private static final int BAR_OUTLINE = 1;
    private static final float EMPTY_ALPHA_SCALE = 0.4f;

    private AbilityResourceHudOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PlayerAbilities.id("ability_resources"), new AbilityResourceHudOverlay());
    }

    @Override
    public void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        AbilityClientConfig.ResourcePosition position = AbilityClientConfig.RESOURCE_POSITION.get();
        if (minecraft.player == null || minecraft.options.hideGui || minecraft.screen != null
                || position == AbilityClientConfig.ResourcePosition.OFF) {
            return;
        }
        SequencedMap<Ability, AbilityResourceState> resources =
                minecraft.player.getData(AbilityAttachments.ABILITY_DATA).getResourcesOldestGainFirst();
        if (resources.isEmpty()) {
            return;
        }
        boolean stacksUpward = position == AbilityClientConfig.ResourcePosition.HOTBAR;
        int centerX = guiGraphics.guiWidth() / 2;
        int stackCursor = stacksUpward ? topOfVanillaItemName(guiGraphics, minecraft) - GAP_ABOVE_ITEM_NAME
                : guiGraphics.guiHeight() / 2 + offsetBelowCrosshair(minecraft);
        int shownCount = 0;
        for (AbilityResourceState state : resources.reversed().values()) {
            if (state.fadeAlpha() <= 0) {
                continue;
            }
            boolean drawnAsPips = state.getMaxValue() <= LARGEST_MAX_DRAWN_AS_PIPS;
            int height = drawnAsPips ? PIP_HEIGHT : BAR_HEIGHT + 2 * BAR_OUTLINE;
            int top = stacksUpward ? stackCursor - height : stackCursor;
            if (drawnAsPips) {
                renderPips(guiGraphics, state, centerX, top);
            } else {
                renderContinuousBar(guiGraphics, state, centerX, top);
            }
            if (++shownCount == MAX_RESOURCES_SHOWN) {
                return;
            }
            stackCursor += (stacksUpward ? -1 : 1) * (height + GAP_BETWEEN_RESOURCES);
        }
    }

    private static int offsetBelowCrosshair(Minecraft minecraft) {
        return minecraft.options.attackIndicator().get() == AttackIndicatorStatus.CROSSHAIR
                ? OFFSET_BELOW_CROSSHAIR_ATTACK_INDICATOR : OFFSET_BELOW_CROSSHAIR;
    }

    private static int topOfVanillaItemName(GuiGraphics guiGraphics, Minecraft minecraft) {
        int tallestStatusColumn = Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight);
        return guiGraphics.guiHeight() - Math.max(VANILLA_ITEM_NAME_HEIGHT_ABOVE_SCREEN_BOTTOM, tallestStatusColumn);
    }

    private static void renderPips(GuiGraphics guiGraphics, AbilityResourceState state, int centerX, int top) {
        int emptyColor = emptyColor(state);
        float displayedValue = state.displayedValueWithDecayDrain();
        int rowWidth = state.getMaxValue() * (PIP_WIDTH + PIP_GAP) - PIP_GAP;
        int pipX = centerX - rowWidth / 2;
        for (int pip = 0; pip < state.getMaxValue(); pip++) {
            int filledWidth = Mth.ceil(PIP_WIDTH * Mth.clamp(displayedValue - pip, 0.0f, 1.0f));
            guiGraphics.fill(pipX, top, pipX + filledWidth, top + PIP_HEIGHT, pipColor(state, pip));
            guiGraphics.fill(pipX + filledWidth, top, pipX + PIP_WIDTH, top + PIP_HEIGHT, emptyColor);
            pipX += PIP_WIDTH + PIP_GAP;
        }
    }

    private static void renderContinuousBar(GuiGraphics guiGraphics, AbilityResourceState state, int centerX, int top) {
        int barX = centerX - BAR_WIDTH / 2;
        int barY = top + BAR_OUTLINE;
        int filledWidth = Mth.ceil(BAR_WIDTH * Mth.clamp(state.displayedValueWithDecayDrain() / state.getMaxValue(), 0.0f, 1.0f));
        guiGraphics.renderOutline(barX - BAR_OUTLINE, top, BAR_WIDTH + 2 * BAR_OUTLINE, BAR_HEIGHT + 2 * BAR_OUTLINE,
                scaleAlpha(state.getColors().frameArgb(), state.fadeAlpha()));
        fillBarInSegmentColors(guiGraphics, state, barX, barY, filledWidth);
        guiGraphics.fill(barX + filledWidth, barY, barX + BAR_WIDTH, barY + BAR_HEIGHT, emptyColor(state));
    }

    private static void fillBarInSegmentColors(GuiGraphics guiGraphics, AbilityResourceState state, int barX, int barY,
                                               int filledWidth) {
        List<ResourceBarSegment> segments = state.getBarSegments();
        if (segments.isEmpty()) {
            guiGraphics.fill(barX, barY, barX + filledWidth, barY + BAR_HEIGHT, filledColor(state));
            return;
        }
        long totalAmount = totalAmount(segments);
        long amountDrawn = 0;
        int segmentLeft = barX;
        for (ResourceBarSegment segment : segments) {
            amountDrawn += segment.amount();
            int segmentRight = barX + (int) (filledWidth * amountDrawn / totalAmount);
            guiGraphics.fill(segmentLeft, barY, segmentRight, barY + BAR_HEIGHT,
                    scaleAlpha(segment.colorArgb(), state.fadeAlpha()));
            segmentLeft = segmentRight;
        }
    }

    private static int pipColor(AbilityResourceState state, int pip) {
        List<ResourceBarSegment> segments = state.getBarSegments();
        if (segments.isEmpty()) {
            return filledColor(state);
        }
        double amountAtPipCenter = (pip + 0.5) / Math.max(1, state.getValue()) * totalAmount(segments);
        long amountPassed = 0;
        for (ResourceBarSegment segment : segments) {
            amountPassed += segment.amount();
            if (amountPassed > amountAtPipCenter) {
                return scaleAlpha(segment.colorArgb(), state.fadeAlpha());
            }
        }
        return scaleAlpha(segments.getLast().colorArgb(), state.fadeAlpha());
    }

    private static long totalAmount(List<ResourceBarSegment> segments) {
        long totalAmount = 0;
        for (ResourceBarSegment segment : segments) {
            totalAmount += segment.amount();
        }
        return totalAmount;
    }

    private static int filledColor(AbilityResourceState state) {
        AbilityResourceColors colors = state.getColors();
        return scaleAlpha(state.getValue() >= state.getMaxValue() ? colors.fillAtMaxArgb() : colors.fillArgb(), state.fadeAlpha());
    }

    private static int emptyColor(AbilityResourceState state) {
        return scaleAlpha(state.getColors().frameArgb(), state.fadeAlpha() * EMPTY_ALPHA_SCALE);
    }

    private static int scaleAlpha(int argb, float alphaScale) {
        return FastColor.ARGB32.color(Math.round(FastColor.ARGB32.alpha(argb) * alphaScale), argb);
    }
}
