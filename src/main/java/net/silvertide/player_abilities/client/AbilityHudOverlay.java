package net.silvertide.player_abilities.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.Cooldown;
import net.silvertide.player_abilities.config.AbilityClientConfig;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.ActiveUse;
import net.silvertide.player_abilities.data.ActiveEffect;
import net.silvertide.player_abilities.data.RequirementProgress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID, value = Dist.CLIENT)
public final class AbilityHudOverlay implements LayeredDraw.Layer {
    private static final int MARGIN = 4;
    private static final int CELL_SIZE = 22;
    private static final int ICON_SIZE = 20;
    private static final int USE_BAR_WIDTH = 110;
    private static final int USE_BAR_HEIGHT = 11;
    private static final int CELL_BACKGROUND = 0x90101018;
    private static final int CELL_BORDER = 0xB04A4A5A;
    private static final int COOLDOWN_OVERLAY = 0xC0202028;
    private static final int CONTEXTUAL_TICKS = 300;
    private static final int USE_BAR_BACKGROUND = 0x90101018;
    private static final int USE_BAR_FILL = 0xE050C8B4;
    private static final int TEXT_PRIMARY = 0xFFFFFF;
    private static final int TEXT_MUTED = 0xA0A0B0;
    private static final float TEXT_SCALE = 0.8f;
    private static final float EFFECT_TEXT_SCALE = 0.7f;
    private static final int EFFECT_ICON_SIZE = 10;
    private static final int STATUS_LINE_OFFSET = 10;
    private static final int READY_NOTICE_COLOR = 0xFF66DD66;
    private static final int QUICK_CAST_CELL_SIZE = 18;
    private static final int QUICK_CAST_ICON_SIZE = 16;
    private static final int QUICK_CAST_CELL_GAP = 3;
    private static final float QUICK_CAST_TEXT_SCALE = 0.7f;
    private static final float TEXT_ABOVE_ICONS_Z = 200.0f;
    private static final int QUICK_CAST_CELL_SIZE_AT_TEXT_SCALE = (int) (QUICK_CAST_CELL_SIZE / QUICK_CAST_TEXT_SCALE);

    private final Map<Ability, EffectLine> effectLineCache = new HashMap<>();
    private int lastCooldownSeconds = -1;
    private String lastCooldownText = "";
    private int lastUseHalfSeconds = -1;
    private String lastUseText = "";
    private Ability lastRequirementAbility;
    private long lastRequirementKey = -1;
    private String lastRequirementText = "";
    private String lastStatusCooldownPart;
    private String lastStatusRequirementsPart;
    private String lastStatusLine = "";
    private int contextualTicksRemaining;
    private int lastContextualTick = -1;
    private ActiveAbility lastContextualSelected;
    private final List<QuickCastCell> quickCastCells = new ArrayList<>();
    private final int[] lastQuickCastSeconds = new int[AbilityKeyMappings.QUICK_CAST.size()];
    private final String[] lastQuickCastSecondsText = new String[AbilityKeyMappings.QUICK_CAST.size()];
    private int lastQuickCastRefreshTick = -1;

    private record EffectLine(int seconds, Component text) {
    }

    private record QuickCastCell(ActiveAbility ability, String slotNumber) {
    }

    private AbilityHudOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PlayerAbilities.id("ability_hud"), new AbilityHudOverlay());
    }

    @Override
    public void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui) {
            return;
        }
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        ActiveAbility ability = abilityData.getSelected().orElse(null);

        abilityData.getActiveUse().ifPresent(use -> renderUseBar(guiGraphics, minecraft, use));
        renderNotifications(guiGraphics, minecraft);

        AbilityClientConfig.HudDisplay displayMode = AbilityClientConfig.HUD_DISPLAY.get();
        AbilityClientConfig.HudPosition position = AbilityClientConfig.HUD_POSITION.get();
        boolean rightSide = position.isRight();
        boolean topSide = position.isTop();
        int cellX = rightSide ? guiGraphics.guiWidth() - MARGIN - CELL_SIZE : MARGIN;
        int cellY = topSide ? MARGIN : guiGraphics.guiHeight() - MARGIN - CELL_SIZE;
        boolean widgetVisible;
        if (displayMode == AbilityClientConfig.HudDisplay.ALWAYS) {
            widgetVisible = true;
        } else if (displayMode == AbilityClientConfig.HudDisplay.NEVER) {
            widgetVisible = false;
        } else {
            widgetVisible = isContextuallyVisible(player, abilityData, ability);
        }
        boolean showBareIcon = !widgetVisible && displayMode == AbilityClientConfig.HudDisplay.MINIMIZE && ability != null;
        int stackCursor;
        if (ability != null && (widgetVisible || showBareIcon)) {
            stackCursor = topSide ? cellY + CELL_SIZE + 4 : cellY - 4;
        } else {
            stackCursor = topSide ? MARGIN : guiGraphics.guiHeight() - MARGIN;
        }
        refreshQuickCastCellsOncePerTick(player, abilityData);
        if (isQuickCastStripVisible(displayMode, widgetVisible, abilityData)) {
            stackCursor = renderQuickCastStrip(guiGraphics, minecraft, abilityData, stackCursor, rightSide, topSide);
        }
        int effectsCursor = renderReadyNotices(guiGraphics, minecraft, stackCursor, rightSide, topSide);
        if (!widgetVisible) {
            if (showBareIcon) {
                renderIconCell(guiGraphics, minecraft, ability, cellX, cellY);
                renderCooldownShade(guiGraphics, abilityData.getCooldown(ability), cellX, cellY, CELL_SIZE);
            }
            return;
        }
        renderEffects(guiGraphics, minecraft, abilityData, effectsCursor, rightSide, topSide);
        if (ability != null) {
            renderSelectedCell(guiGraphics, minecraft, abilityData, ability, cellX, cellY, rightSide);
        }
    }

    private boolean isContextuallyVisible(LocalPlayer player, AbilityData abilityData, ActiveAbility selected) {
        if (player.tickCount < lastContextualTick) {
            lastContextualTick = -1;
            lastContextualSelected = null;
            contextualTicksRemaining = 0;
        }
        if (player.tickCount != lastContextualTick) {
            lastContextualTick = player.tickCount;
            boolean activity = selected != lastContextualSelected || abilityData.getActiveUse().isPresent();
            lastContextualSelected = selected;
            if (activity) {
                contextualTicksRemaining = CONTEXTUAL_TICKS;
            } else if (contextualTicksRemaining > 0) {
                contextualTicksRemaining--;
            }
        }
        return contextualTicksRemaining > 0;
    }

    private void renderIconCell(GuiGraphics guiGraphics, Minecraft minecraft, ActiveAbility ability, int cellX, int cellY) {
        guiGraphics.fill(cellX - 1, cellY - 1, cellX + CELL_SIZE + 1, cellY + CELL_SIZE + 1, CELL_BORDER);
        guiGraphics.fill(cellX, cellY, cellX + CELL_SIZE, cellY + CELL_SIZE, CELL_BACKGROUND);
        AbilityIcons.render(guiGraphics, minecraft.font, ability,
                cellX + (CELL_SIZE - ICON_SIZE) / 2, cellY + (CELL_SIZE - ICON_SIZE) / 2, ICON_SIZE);
    }

    private void renderCooldownShade(GuiGraphics guiGraphics, Optional<Cooldown> cooldown, int cellX, int cellY, int cellSize) {
        cooldown.ifPresent(activeCooldown -> {
            float remainingFraction = activeCooldown.totalTicks() <= 0 ? 0.0f
                    : (float) activeCooldown.remainingTicks() / activeCooldown.totalTicks();
            int overlayHeight = Mth.ceil(cellSize * remainingFraction);
            guiGraphics.fill(cellX, cellY + cellSize - overlayHeight, cellX + cellSize, cellY + cellSize, COOLDOWN_OVERLAY);
        });
    }

    private void refreshQuickCastCellsOncePerTick(LocalPlayer player, AbilityData abilityData) {
        if (player.tickCount == lastQuickCastRefreshTick) {
            return;
        }
        lastQuickCastRefreshTick = player.tickCount;
        quickCastCells.clear();
        List<ActiveAbility> pinned = null;
        for (int pinSlot = 0; pinSlot < AbilityKeyMappings.QUICK_CAST.size(); pinSlot++) {
            KeyMapping quickCastKey = AbilityKeyMappings.QUICK_CAST.get(pinSlot);
            if (quickCastKey.isUnbound()) {
                continue;
            }
            if (pinned == null) {
                pinned = abilityData.getPinned();
            }
            if (pinSlot < pinned.size()) {
                quickCastCells.add(new QuickCastCell(pinned.get(pinSlot), String.valueOf(pinSlot + 1)));
            }
        }
    }

    private boolean isQuickCastStripVisible(AbilityClientConfig.HudDisplay displayMode, boolean widgetVisible,
                                            AbilityData abilityData) {
        if (quickCastCells.isEmpty() || displayMode == AbilityClientConfig.HudDisplay.NEVER) {
            return false;
        }
        if (widgetVisible || displayMode == AbilityClientConfig.HudDisplay.MINIMIZE) {
            return true;
        }
        for (QuickCastCell cell : quickCastCells) {
            if (abilityData.isOnCooldown(cell.ability())) {
                return true;
            }
        }
        return false;
    }

    private int renderQuickCastStrip(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                                     int stackCursor, boolean rightSide, boolean topSide) {
        int cellStride = QUICK_CAST_CELL_SIZE + QUICK_CAST_CELL_GAP;
        int stripWidth = quickCastCells.size() * cellStride - QUICK_CAST_CELL_GAP;
        int stripX = rightSide ? guiGraphics.guiWidth() - MARGIN - stripWidth : MARGIN;
        int stripY = topSide ? stackCursor : stackCursor - QUICK_CAST_CELL_SIZE;
        for (int cellIndex = 0; cellIndex < quickCastCells.size(); cellIndex++) {
            renderQuickCastCell(guiGraphics, minecraft, abilityData, cellIndex, stripX + cellIndex * cellStride, stripY);
        }
        return stackCursor + (topSide ? 1 : -1) * (QUICK_CAST_CELL_SIZE + 4);
    }

    private void renderQuickCastCell(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                                     int cellIndex, int cellX, int cellY) {
        QuickCastCell cell = quickCastCells.get(cellIndex);
        guiGraphics.fill(cellX - 1, cellY - 1, cellX + QUICK_CAST_CELL_SIZE + 1, cellY + QUICK_CAST_CELL_SIZE + 1, CELL_BORDER);
        guiGraphics.fill(cellX, cellY, cellX + QUICK_CAST_CELL_SIZE, cellY + QUICK_CAST_CELL_SIZE, CELL_BACKGROUND);
        int iconInset = (QUICK_CAST_CELL_SIZE - QUICK_CAST_ICON_SIZE) / 2;
        AbilityIcons.render(guiGraphics, minecraft.font, cell.ability(), cellX + iconInset, cellY + iconInset, QUICK_CAST_ICON_SIZE);
        Optional<Cooldown> cooldown = abilityData.getCooldown(cell.ability());
        renderCooldownShade(guiGraphics, cooldown, cellX, cellY, QUICK_CAST_CELL_SIZE);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(cellX, cellY, TEXT_ABOVE_ICONS_Z);
        guiGraphics.pose().scale(QUICK_CAST_TEXT_SCALE, QUICK_CAST_TEXT_SCALE, 1.0f);
        if (cooldown.isPresent()) {
            String secondsText = quickCastSecondsText(cellIndex, cooldown.get());
            guiGraphics.drawString(minecraft.font, secondsText,
                    (QUICK_CAST_CELL_SIZE_AT_TEXT_SCALE - minecraft.font.width(secondsText)) / 2, 2, TEXT_PRIMARY);
        }
        guiGraphics.drawString(minecraft.font, cell.slotNumber(),
                QUICK_CAST_CELL_SIZE_AT_TEXT_SCALE - minecraft.font.width(cell.slotNumber()),
                QUICK_CAST_CELL_SIZE_AT_TEXT_SCALE - minecraft.font.lineHeight + 1, TEXT_MUTED);
        guiGraphics.pose().popPose();
    }

    private String quickCastSecondsText(int cellIndex, Cooldown cooldown) {
        int seconds = (cooldown.remainingTicks() + 19) / 20;
        if (seconds != lastQuickCastSeconds[cellIndex] || lastQuickCastSecondsText[cellIndex] == null) {
            lastQuickCastSeconds[cellIndex] = seconds;
            lastQuickCastSecondsText[cellIndex] = String.valueOf(seconds);
        }
        return lastQuickCastSecondsText[cellIndex];
    }

    private void renderSelectedCell(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                                    ActiveAbility ability, int cellX, int cellY, boolean rightSide) {
        renderIconCell(guiGraphics, minecraft, ability, cellX, cellY);
        Optional<Cooldown> cooldown = abilityData.getCooldown(ability);
        renderCooldownShade(guiGraphics, cooldown, cellX, cellY, CELL_SIZE);
        int textAnchorX = rightSide ? cellX - 4 : cellX + CELL_SIZE + 4;
        String requirementsText = requirementsText(abilityData, ability);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(textAnchorX, cellY + 4, 0);
        guiGraphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
        drawAligned(guiGraphics, minecraft,
                AbilityIcons.nameWithLevel(ability, abilityData.getEffectiveLevel(ability)), 0, TEXT_PRIMARY, rightSide);
        if (cooldown.isPresent()) {
            drawAligned(guiGraphics, minecraft, statusLine(cooldownText(cooldown.get()), requirementsText),
                    STATUS_LINE_OFFSET, TEXT_MUTED, rightSide);
        } else if (!requirementsText.isEmpty()) {
            drawAligned(guiGraphics, minecraft, requirementsText, STATUS_LINE_OFFSET, TEXT_MUTED, rightSide);
        } else {
            drawAligned(guiGraphics, minecraft, AbilityIcons.READY, STATUS_LINE_OFFSET, TEXT_MUTED, rightSide);
        }
        guiGraphics.pose().popPose();
    }

    private void drawAligned(GuiGraphics guiGraphics, Minecraft minecraft, Component text, int y, int color, boolean rightSide) {
        guiGraphics.drawString(minecraft.font, text, rightSide ? -minecraft.font.width(text) : 0, y, color);
    }

    private void drawAligned(GuiGraphics guiGraphics, Minecraft minecraft, String text, int y, int color, boolean rightSide) {
        guiGraphics.drawString(minecraft.font, text, rightSide ? -minecraft.font.width(text) : 0, y, color);
    }

    private String requirementsText(AbilityData abilityData, ActiveAbility ability) {
        Optional<RequirementProgress> progress = abilityData.getRequirementProgress(ability);
        if (progress.isEmpty()) {
            lastRequirementAbility = ability;
            lastRequirementKey = -1;
            lastRequirementText = "";
            return "";
        }
        int level = abilityData.getEffectiveLevel(ability);
        int killRequirement = AbilityConfigs.killRequirement(ability, level);
        float damageRequirement = AbilityConfigs.damageTakenRequirement(ability, level);
        int kills = Math.min(progress.get().getKills(), killRequirement);
        int damage = (int) Math.min(progress.get().getDamageTaken(), damageRequirement);
        long key = packRequirementCacheKey(AbilityConfigs.generation(), level, kills, damage);
        if (ability != lastRequirementAbility || key != lastRequirementKey) {
            lastRequirementAbility = ability;
            lastRequirementKey = key;
            lastRequirementText = AbilityIcons.requirementFragment(progress.get(), killRequirement, damageRequirement);
        }
        return lastRequirementText;
    }

    private String statusLine(String cooldownPart, String requirementsPart) {
        if (requirementsPart.isEmpty()) {
            return cooldownPart;
        }
        if (cooldownPart != lastStatusCooldownPart || requirementsPart != lastStatusRequirementsPart) {
            lastStatusCooldownPart = cooldownPart;
            lastStatusRequirementsPart = requirementsPart;
            lastStatusLine = cooldownPart + " " + requirementsPart;
        }
        return lastStatusLine;
    }

    private String cooldownText(Cooldown cooldown) {
        int seconds = (cooldown.remainingTicks() + 19) / 20;
        if (seconds != lastCooldownSeconds) {
            lastCooldownSeconds = seconds;
            lastCooldownText = AbilityIcons.formatCooldown(cooldown.remainingTicks());
        }
        return lastCooldownText;
    }

    private void renderNotifications(GuiGraphics guiGraphics, Minecraft minecraft) {
        if (AbilityNotifications.activatedNotices().isEmpty()) {
            return;
        }
        int bannerY = guiGraphics.guiHeight() / 3;
        for (AbilityNotifications.Notice notice : AbilityNotifications.activatedNotices()) {
            AbilityIcons.render(guiGraphics, minecraft.font, notice.ability(), MARGIN, bannerY, ICON_SIZE);
            int textX = MARGIN + ICON_SIZE + 4;
            guiGraphics.drawString(minecraft.font, notice.title(), textX, bannerY + 2, TEXT_PRIMARY);
            guiGraphics.drawString(minecraft.font, notice.subtitle(), textX, bannerY + 2 + minecraft.font.lineHeight, TEXT_MUTED);
            bannerY += ICON_SIZE + 6;
        }
    }

    private int renderReadyNotices(GuiGraphics guiGraphics, Minecraft minecraft, int stackCursor,
                                   boolean rightSide, boolean topSide) {
        if (AbilityNotifications.readyNotices().isEmpty()) {
            return stackCursor;
        }
        for (AbilityNotifications.Notice notice : AbilityNotifications.readyNotices()) {
            int lineY = topSide ? stackCursor : stackCursor - minecraft.font.lineHeight;
            int lineX = rightSide ? guiGraphics.guiWidth() - MARGIN - minecraft.font.width(notice.title()) : MARGIN;
            guiGraphics.drawString(minecraft.font, notice.title(), lineX, lineY, READY_NOTICE_COLOR);
            stackCursor += (topSide ? 1 : -1) * (minecraft.font.lineHeight + 2);
        }
        return stackCursor;
    }

    private static long packRequirementCacheKey(int configGeneration, int level, int cappedKills, int cappedDamage) {
        return (long) configGeneration << 52 | (long) level << 40 | (long) cappedKills << 20 | cappedDamage;
    }

    private void renderUseBar(GuiGraphics guiGraphics, Minecraft minecraft, ActiveUse use) {
        int totalTicks = use.getTotalTicks();
        if (totalTicks <= 0) {
            return;
        }
        float progress = Math.min(1.0f, (float) use.getElapsedTicks() / totalTicks);
        int remainingTicks = Math.max(0, totalTicks - use.getElapsedTicks());
        int centerX = guiGraphics.guiWidth() / 2;
        int barX = centerX - USE_BAR_WIDTH / 2;
        int barY = guiGraphics.guiHeight() / 2 + guiGraphics.guiHeight() / 8;
        guiGraphics.drawCenteredString(minecraft.font,
                AbilityIcons.nameWithLevel(use.getAbility(), use.getLevel()),
                centerX, barY - minecraft.font.lineHeight - 3, TEXT_PRIMARY);
        guiGraphics.fill(barX - 1, barY - 1, barX + USE_BAR_WIDTH + 1, barY + USE_BAR_HEIGHT + 1, CELL_BORDER);
        guiGraphics.fill(barX, barY, barX + USE_BAR_WIDTH, barY + USE_BAR_HEIGHT, USE_BAR_BACKGROUND);
        guiGraphics.fill(barX, barY, barX + Mth.ceil(USE_BAR_WIDTH * progress), barY + USE_BAR_HEIGHT, USE_BAR_FILL);
        int useHalfSeconds = remainingTicks / 2;
        if (useHalfSeconds != lastUseHalfSeconds) {
            lastUseHalfSeconds = useHalfSeconds;
            lastUseText = String.format(Locale.ROOT, "%.1fs", remainingTicks / 20.0f);
        }
        guiGraphics.drawCenteredString(minecraft.font, lastUseText, centerX,
                barY + (USE_BAR_HEIGHT - minecraft.font.lineHeight) / 2 + 1, TEXT_PRIMARY);
    }

    private void renderEffects(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                               int stackCursor, boolean rightSide, boolean topSide) {
        Map<Ability, ActiveEffect> effects = abilityData.getActiveEffects();
        if (effects.isEmpty()) {
            if (!effectLineCache.isEmpty()) {
                effectLineCache.clear();
            }
            return;
        }
        effectLineCache.keySet().retainAll(effects.keySet());
        for (Map.Entry<Ability, ActiveEffect> entry : effects.entrySet()) {
            int lineY = topSide ? stackCursor : stackCursor - EFFECT_ICON_SIZE;
            int iconX = rightSide ? guiGraphics.guiWidth() - MARGIN - EFFECT_ICON_SIZE : MARGIN;
            AbilityIcons.render(guiGraphics, minecraft.font, entry.getKey(), iconX, lineY, EFFECT_ICON_SIZE);
            Component text = effectLine(entry.getKey(), entry.getValue());
            float textX = rightSide ? iconX - 2 - minecraft.font.width(text) * EFFECT_TEXT_SCALE
                    : iconX + EFFECT_ICON_SIZE + 2;
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(textX, lineY + 2, 0);
            guiGraphics.pose().scale(EFFECT_TEXT_SCALE, EFFECT_TEXT_SCALE, 1.0f);
            guiGraphics.drawString(minecraft.font, text, 0, 0, TEXT_MUTED);
            guiGraphics.pose().popPose();
            stackCursor += (topSide ? 1 : -1) * (EFFECT_ICON_SIZE + 2);
        }
    }

    private Component effectLine(Ability ability, ActiveEffect effect) {
        int totalSeconds = effect.getRemainingTicks() / 20;
        EffectLine cached = effectLineCache.get(ability);
        if (cached == null || cached.seconds() != totalSeconds) {
            String timer = String.format(Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
            cached = new EffectLine(totalSeconds, AbilityIcons.name(ability).copy().append(" " + timer));
            effectLineCache.put(ability, cached);
        }
        return cached.text();
    }
}
