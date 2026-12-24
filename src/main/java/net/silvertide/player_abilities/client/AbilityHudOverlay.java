package net.silvertide.player_abilities.client;

import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.Cooldown;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.config.AbilityClientConfig;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.data.ActiveAura;
import net.silvertide.player_abilities.data.ActiveShield;
import net.silvertide.player_abilities.data.ActiveUse;
import net.silvertide.player_abilities.data.ActiveEffect;
import net.silvertide.player_abilities.data.RequirementProgress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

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
    private static final int RECHARGE_BAR_HEIGHT = 2;
    private static final int RECHARGE_BAR_FILL = 0xE050C8B4;
    private static final int CONTEXTUAL_TICKS = 300;
    private static final int USE_BAR_BACKGROUND = 0x90101018;
    private static final int USE_BAR_FILL = 0xE050C8B4;
    private static final int TEXT_PRIMARY = 0xFFFFFF;
    private static final int TEXT_MUTED = 0xA0A0B0;
    private static final float TEXT_SCALE = 0.8f;
    private static final float EFFECT_TEXT_SCALE = 0.7f;
    private static final int EFFECT_ICON_SIZE = 10;
    private static final int AURA_SWATCH_SIZE = 6;
    private static final int STATUS_LINE_WITHOUT_TIMER = -1;
    private static final int SHIELD_GAUGE_WIDTH = 4;
    private static final int SHIELD_GAUGE_EMPTY_ALPHA = 0x50;
    private static final float STATUS_CURSOR_NOT_YET_PLACED = Float.NaN;
    private static final float STATUS_SLIDE_PIXELS_PER_MILLISECOND = 0.12f;
    private static final int STATUS_LINE_OFFSET = 10;
    private static final int READY_NOTICE_COLOR = 0xFF66DD66;
    private static final int MESSAGE_ROW_HEIGHT = 12;
    private static final int MESSAGE_PADDING = 2;
    private static final int MESSAGE_GAP_ABOVE_PLAYER_BARS = 4;
    private static final int MESSAGE_BACKGROUND_ALPHA = 0x40;
    private static final int LOWEST_TEXT_ALPHA_NOT_DRAWN_OPAQUE = 4;
    private static final int QUICK_CAST_CELL_SIZE = 14;
    private static final int QUICK_CAST_ICON_SIZE = 12;
    private static final int QUICK_CAST_CELL_GAP = 2;
    private static final float QUICK_CAST_TEXT_SCALE = 0.7f;
    private static final float TEXT_ABOVE_ICONS_Z = 200.0f;
    private static final int QUICK_CAST_CELL_SIZE_AT_TEXT_SCALE = (int) (QUICK_CAST_CELL_SIZE / QUICK_CAST_TEXT_SCALE);

    private final Map<Ability, EffectLine> effectLineCache = new HashMap<>();
    private final Map<Aura, EffectLine> auraLineCache = new HashMap<>();
    private final Map<ActiveShield, ShieldLine> shieldLineCache = new WeakHashMap<>();
    private float slidingStatusCursor = STATUS_CURSOR_NOT_YET_PLACED;
    private long lastStatusSlideMillis;
    private AbilityClientConfig.HudPosition lastStatusSlidePosition;
    private int lastStatusSlideGuiHeight;
    private int lastCooldownSeconds = -1;
    private int lastCooldownCharges = -1;
    private int lastCooldownMaxCharges = -1;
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

    private record ShieldLine(int seconds, int roundedAmount, Component text) {
    }

    private record QuickCastCell(ActiveAbility ability, String slotNumber) {
    }

    private AbilityHudOverlay() {
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(PlayerAbilities.id("ability_hud"), new AbilityHudOverlay());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player != null && !minecraft.isPaused() && player.hasData(AbilityAttachments.SHIELD_DATA)) {
            player.getData(AbilityAttachments.SHIELD_DATA).tickClient();
        }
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
        int statusCursor = renderReadyNotices(guiGraphics, minecraft, stackCursor, rightSide, topSide);
        int messagesCursor = statusCursor;
        guiGraphics.enableScissor(0, topSide ? statusCursor : 0, guiGraphics.guiWidth(),
                topSide ? guiGraphics.guiHeight() : statusCursor);
        if (isStatusVisible(displayMode, widgetVisible)) {
            int slidingCursor = slideStatusCursorToward(statusCursor, position, guiGraphics.guiHeight());
            int indicatorsCursor = renderEffects(guiGraphics, minecraft, abilityData, slidingCursor, rightSide, topSide);
            int aurasCursor = renderIndicators(guiGraphics, minecraft, abilityData, indicatorsCursor, rightSide, topSide);
            int shieldsCursor = renderAuras(guiGraphics, minecraft, player, aurasCursor, rightSide, topSide);
            messagesCursor = renderShields(guiGraphics, minecraft, player, shieldsCursor, rightSide, topSide);
        } else {
            slidingStatusCursor = STATUS_CURSOR_NOT_YET_PLACED;
        }
        if (!topSide) {
            messagesCursor = Math.min(messagesCursor, lowestMessageEdgeAbovePlayerBars(guiGraphics, minecraft));
        }
        renderMessages(guiGraphics, minecraft, messagesCursor, rightSide, topSide,
                deltaTracker.getGameTimeDeltaPartialTick(true));
        guiGraphics.disableScissor();
        if (!widgetVisible) {
            if (showBareIcon) {
                renderIconCell(guiGraphics, minecraft, ability, cellX, cellY);
                renderUnavailableShade(guiGraphics, abilityData, ability, cellX, cellY, CELL_SIZE);
                renderChargeCount(guiGraphics, minecraft, abilityData, ability, cellX, cellY, CELL_SIZE);
            }
            return;
        }
        if (ability != null) {
            renderSelectedCell(guiGraphics, minecraft, abilityData, ability, cellX, cellY, rightSide);
        }
    }

    private static boolean isStatusVisible(AbilityClientConfig.HudDisplay displayMode, boolean widgetVisible) {
        return switch (AbilityClientConfig.HUD_STATUS_DISPLAY.get()) {
            case ALWAYS -> displayMode != AbilityClientConfig.HudDisplay.NEVER;
            case WITH_HUD -> widgetVisible;
            case OFF -> false;
        };
    }

    private int slideStatusCursorToward(int targetCursor, AbilityClientConfig.HudPosition position, int guiHeight) {
        long nowMillis = Util.getMillis();
        boolean layoutChanged = position != lastStatusSlidePosition || guiHeight != lastStatusSlideGuiHeight;
        if (Float.isNaN(slidingStatusCursor) || layoutChanged) {
            slidingStatusCursor = targetCursor;
        } else {
            float furthestSlide = (nowMillis - lastStatusSlideMillis) * STATUS_SLIDE_PIXELS_PER_MILLISECOND;
            slidingStatusCursor += Mth.clamp(targetCursor - slidingStatusCursor, -furthestSlide, furthestSlide);
        }
        lastStatusSlideMillis = nowMillis;
        lastStatusSlidePosition = position;
        lastStatusSlideGuiHeight = guiHeight;
        return Math.round(slidingStatusCursor);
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

    private void renderUnavailableShade(GuiGraphics guiGraphics, AbilityData abilityData, ActiveAbility ability,
                                        int cellX, int cellY, int cellSize) {
        if (abilityData.isOffInAdventureMode(ability)) {
            guiGraphics.fill(cellX, cellY, cellX + cellSize, cellY + cellSize, COOLDOWN_OVERLAY);
            return;
        }
        abilityData.getCooldown(ability).ifPresent(activeCooldown -> {
            float remainingFraction = activeCooldown.totalTicks() <= 0 ? 0.0f
                    : (float) activeCooldown.remainingTicks() / activeCooldown.totalTicks();
            if (activeCooldown.hasChargeAvailable()) {
                int rechargedWidth = Mth.floor(cellSize * (1.0f - remainingFraction));
                guiGraphics.fill(cellX, cellY + cellSize - RECHARGE_BAR_HEIGHT, cellX + cellSize, cellY + cellSize,
                        COOLDOWN_OVERLAY);
                guiGraphics.fill(cellX, cellY + cellSize - RECHARGE_BAR_HEIGHT, cellX + rechargedWidth, cellY + cellSize,
                        RECHARGE_BAR_FILL);
                return;
            }
            int overlayHeight = Mth.ceil(cellSize * remainingFraction);
            guiGraphics.fill(cellX, cellY + cellSize - overlayHeight, cellX + cellSize, cellY + cellSize, COOLDOWN_OVERLAY);
        });
    }

    private void renderChargeCount(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                                   ActiveAbility ability, int cellX, int cellY, int cellSize) {
        if (abilityData.getMaxCharges(ability) <= 1 || abilityData.isOnCooldown(ability)) {
            return;
        }
        String chargeCount = String.valueOf(abilityData.getAvailableCharges(ability));
        float countTop = cellY + cellSize - RECHARGE_BAR_HEIGHT - minecraft.font.lineHeight * QUICK_CAST_TEXT_SCALE;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(cellX + 1, countTop, TEXT_ABOVE_ICONS_Z);
        guiGraphics.pose().scale(QUICK_CAST_TEXT_SCALE, QUICK_CAST_TEXT_SCALE, 1.0f);
        guiGraphics.drawString(minecraft.font, chargeCount, 0, 0, TEXT_PRIMARY);
        guiGraphics.pose().popPose();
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
        renderUnavailableShade(guiGraphics, abilityData, cell.ability(), cellX, cellY, QUICK_CAST_CELL_SIZE);
        renderChargeCount(guiGraphics, minecraft, abilityData, cell.ability(), cellX, cellY,
                QUICK_CAST_CELL_SIZE);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(cellX, cellY, TEXT_ABOVE_ICONS_Z);
        guiGraphics.pose().scale(QUICK_CAST_TEXT_SCALE, QUICK_CAST_TEXT_SCALE, 1.0f);
        if (cooldown.isPresent() && !cooldown.get().hasChargeAvailable()) {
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
        renderUnavailableShade(guiGraphics, abilityData, ability, cellX, cellY, CELL_SIZE);
        renderChargeCount(guiGraphics, minecraft, abilityData, ability, cellX, cellY, CELL_SIZE);
        int textAnchorX = rightSide ? cellX - 4 : cellX + CELL_SIZE + 4;
        String requirementsText = requirementsText(abilityData, ability);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(textAnchorX, cellY + 4, 0);
        guiGraphics.pose().scale(TEXT_SCALE, TEXT_SCALE, 1.0f);
        drawAligned(guiGraphics, minecraft,
                AbilityIcons.nameWithLevel(ability, abilityData.getEffectiveLevel(ability)), 0, TEXT_PRIMARY, rightSide);
        if (abilityData.isOffInAdventureMode(ability)) {
            drawAligned(guiGraphics, minecraft, AbilityIcons.DISABLED, STATUS_LINE_OFFSET, TEXT_MUTED, rightSide);
        } else if (cooldown.isPresent()) {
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
        boolean chargesChanged = cooldown.availableCharges() != lastCooldownCharges
                || cooldown.maxCharges() != lastCooldownMaxCharges;
        if (seconds != lastCooldownSeconds || chargesChanged) {
            lastCooldownSeconds = seconds;
            lastCooldownCharges = cooldown.availableCharges();
            lastCooldownMaxCharges = cooldown.maxCharges();
            lastCooldownText = AbilityIcons.cooldownStatus(cooldown);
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

    private static int lowestMessageEdgeAbovePlayerBars(GuiGraphics guiGraphics, Minecraft minecraft) {
        int playerBarsHeight = Math.max(minecraft.gui.leftHeight, minecraft.gui.rightHeight);
        return guiGraphics.guiHeight() - playerBarsHeight - MESSAGE_GAP_ABOVE_PLAYER_BARS;
    }

    private void renderMessages(GuiGraphics guiGraphics, Minecraft minecraft, int stackCursor,
                                boolean rightSide, boolean topSide, float partialTick) {
        List<HudMessageStack.Message> messages = AbilityNotifications.MESSAGES.oldestFirst();
        if (messages.isEmpty()) {
            return;
        }
        float rowEdge = stackCursor;
        for (HudMessageStack.Message message : messages) {
            float remainingFraction = 1.0f - message.fadeOutProgress(partialTick);
            float occupiedHeight = MESSAGE_ROW_HEIGHT * remainingFraction;
            float rowTop = topSide ? rowEdge + occupiedHeight - MESSAGE_ROW_HEIGHT : rowEdge - occupiedHeight;
            int clipEdge = Math.round(rowEdge);
            guiGraphics.enableScissor(0, topSide ? clipEdge : 0, guiGraphics.guiWidth(),
                    topSide ? guiGraphics.guiHeight() : clipEdge);
            renderMessage(guiGraphics, minecraft, message, rowTop,
                    remainingFraction * message.fadeInProgress(partialTick), rightSide);
            guiGraphics.disableScissor();
            rowEdge += topSide ? occupiedHeight : -occupiedHeight;
        }
    }

    private void renderMessage(GuiGraphics guiGraphics, Minecraft minecraft, HudMessageStack.Message message, float rowTop,
                               float opacity, boolean rightSide) {
        int textAlpha = Math.round(255 * opacity);
        if (textAlpha < LOWEST_TEXT_ALPHA_NOT_DRAWN_OPAQUE) {
            return;
        }
        int rowWidth = minecraft.font.width(message.text()) + 2 * MESSAGE_PADDING;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(rightSide ? guiGraphics.guiWidth() - MARGIN - rowWidth : MARGIN, rowTop, 0);
        if (AbilityClientConfig.HUD_MESSAGE_BACKGROUND.get()) {
            guiGraphics.fill(0, 0, rowWidth, MESSAGE_ROW_HEIGHT,
                    FastColor.ARGB32.color(Math.round(MESSAGE_BACKGROUND_ALPHA * opacity), CELL_BACKGROUND));
        }
        guiGraphics.drawString(minecraft.font, message.text(), MESSAGE_PADDING, MESSAGE_PADDING,
                FastColor.ARGB32.color(textAlpha, message.colorRgb()));
        guiGraphics.pose().popPose();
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

    private int renderEffects(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                              int stackCursor, boolean rightSide, boolean topSide) {
        Map<Ability, ActiveEffect> effects = abilityData.getActiveEffects();
        if (effects.isEmpty()) {
            if (!effectLineCache.isEmpty()) {
                effectLineCache.clear();
            }
            return stackCursor;
        }
        effectLineCache.keySet().retainAll(effects.keySet());
        for (Map.Entry<Ability, ActiveEffect> entry : effects.entrySet()) {
            int lineY = topSide ? stackCursor : stackCursor - EFFECT_ICON_SIZE;
            int iconX = rightSide ? guiGraphics.guiWidth() - MARGIN - EFFECT_ICON_SIZE : MARGIN;
            AbilityIcons.render(guiGraphics, minecraft.font, entry.getKey(), iconX, lineY, EFFECT_ICON_SIZE);
            if (AbilityClientConfig.HUD_STATUS_LABELS.get()) {
                drawTextBesideEffectIcon(guiGraphics, minecraft, effectLine(entry.getKey(), entry.getValue()), iconX,
                        lineY, rightSide);
            }
            stackCursor += (topSide ? 1 : -1) * (EFFECT_ICON_SIZE + 2);
        }
        return stackCursor;
    }

    private int renderIndicators(GuiGraphics guiGraphics, Minecraft minecraft, AbilityData abilityData,
                                 int stackCursor, boolean rightSide, boolean topSide) {
        for (Ability ability : abilityData.getShownIndicators()) {
            int lineY = topSide ? stackCursor : stackCursor - EFFECT_ICON_SIZE;
            int iconX = rightSide ? guiGraphics.guiWidth() - MARGIN - EFFECT_ICON_SIZE : MARGIN;
            AbilityIcons.render(guiGraphics, minecraft.font, ability, iconX, lineY, EFFECT_ICON_SIZE);
            if (AbilityClientConfig.HUD_STATUS_LABELS.get()) {
                drawTextBesideEffectIcon(guiGraphics, minecraft, AbilityIcons.name(ability), iconX, lineY, rightSide);
            }
            stackCursor += (topSide ? 1 : -1) * (EFFECT_ICON_SIZE + 2);
        }
        return stackCursor;
    }

    private int renderAuras(GuiGraphics guiGraphics, Minecraft minecraft, LocalPlayer player, int stackCursor,
                            boolean rightSide, boolean topSide) {
        if (!player.hasData(AbilityAttachments.AURA_DATA)) {
            return stackCursor;
        }
        for (ActiveAura activeAura : player.getData(AbilityAttachments.AURA_DATA).view()) {
            if (!activeAura.getAura().showsOnHud()) {
                continue;
            }
            int lineY = topSide ? stackCursor : stackCursor - EFFECT_ICON_SIZE;
            int swatchX = rightSide ? guiGraphics.guiWidth() - MARGIN - EFFECT_ICON_SIZE : MARGIN;
            int swatchLeft = swatchX + (EFFECT_ICON_SIZE - AURA_SWATCH_SIZE) / 2;
            int swatchTop = lineY + (EFFECT_ICON_SIZE - AURA_SWATCH_SIZE) / 2;
            guiGraphics.fill(swatchLeft, swatchTop, swatchLeft + AURA_SWATCH_SIZE, swatchTop + AURA_SWATCH_SIZE,
                    FastColor.ARGB32.opaque(activeAura.getAura().getColorRgb()));
            if (AbilityClientConfig.HUD_STATUS_LABELS.get()) {
                drawTextBesideEffectIcon(guiGraphics, minecraft, auraLine(activeAura), swatchX, lineY, rightSide);
            }
            stackCursor += (topSide ? 1 : -1) * (EFFECT_ICON_SIZE + 2);
        }
        return stackCursor;
    }

    private int renderShields(GuiGraphics guiGraphics, Minecraft minecraft, LocalPlayer player, int stackCursor,
                              boolean rightSide, boolean topSide) {
        if (!player.hasData(AbilityAttachments.SHIELD_DATA)) {
            return stackCursor;
        }
        for (ActiveShield activeShield : player.getData(AbilityAttachments.SHIELD_DATA).view()) {
            int lineY = topSide ? stackCursor : stackCursor - EFFECT_ICON_SIZE;
            int swatchX = rightSide ? guiGraphics.guiWidth() - MARGIN - EFFECT_ICON_SIZE : MARGIN;
            int swatchLeft = swatchX + (EFFECT_ICON_SIZE - SHIELD_GAUGE_WIDTH) / 2;
            int gaugeTop = lineY + 1;
            int gaugeBottom = lineY + EFFECT_ICON_SIZE - 1;
            int filledHeight = Mth.ceil((gaugeBottom - gaugeTop)
                    * Mth.clamp(activeShield.getAmount() / activeShield.getMaxAmount(), 0.0f, 1.0f));
            int colorRgb = activeShield.getShield().getColorRgb();
            guiGraphics.fill(swatchLeft, gaugeTop, swatchLeft + SHIELD_GAUGE_WIDTH, gaugeBottom,
                    FastColor.ARGB32.color(SHIELD_GAUGE_EMPTY_ALPHA, colorRgb));
            guiGraphics.fill(swatchLeft, gaugeBottom - filledHeight, swatchLeft + SHIELD_GAUGE_WIDTH, gaugeBottom,
                    FastColor.ARGB32.opaque(colorRgb));
            if (AbilityClientConfig.HUD_STATUS_LABELS.get()) {
                drawTextBesideEffectIcon(guiGraphics, minecraft, shieldLine(activeShield), swatchX, lineY, rightSide);
            }
            stackCursor += (topSide ? 1 : -1) * (EFFECT_ICON_SIZE + 2);
        }
        return stackCursor;
    }

    private Component shieldLine(ActiveShield activeShield) {
        int totalSeconds = activeShield.isInfinite() ? STATUS_LINE_WITHOUT_TIMER : activeShield.getRemainingTicks() / 20;
        int roundedAmount = (int) Math.ceil(activeShield.getAmount());
        ShieldLine cached = shieldLineCache.get(activeShield);
        if (cached == null || cached.seconds() != totalSeconds || cached.roundedAmount() != roundedAmount) {
            MutableComponent text = Component.translatable(activeShield.getShield().getDescriptionId())
                    .append(" " + roundedAmount);
            if (!activeShield.isInfinite()) {
                text.append(String.format(Locale.ROOT, " %d:%02d", totalSeconds / 60, totalSeconds % 60));
            }
            cached = new ShieldLine(totalSeconds, roundedAmount, text);
            shieldLineCache.put(activeShield, cached);
        }
        return cached.text();
    }

    private void drawTextBesideEffectIcon(GuiGraphics guiGraphics, Minecraft minecraft, Component text, int iconX,
                                          int lineY, boolean rightSide) {
        float textX = rightSide ? iconX - 2 - minecraft.font.width(text) * EFFECT_TEXT_SCALE
                : iconX + EFFECT_ICON_SIZE + 2;
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(textX, lineY + 2, 0);
        guiGraphics.pose().scale(EFFECT_TEXT_SCALE, EFFECT_TEXT_SCALE, 1.0f);
        guiGraphics.drawString(minecraft.font, text, 0, 0, TEXT_MUTED);
        guiGraphics.pose().popPose();
    }

    private Component auraLine(ActiveAura activeAura) {
        int totalSeconds = activeAura.isInfinite() ? STATUS_LINE_WITHOUT_TIMER : activeAura.getRemainingTicks() / 20;
        EffectLine cached = auraLineCache.get(activeAura.getAura());
        if (cached == null || cached.seconds() != totalSeconds) {
            Component name = Component.translatable(activeAura.getAura().getDescriptionId());
            Component text = activeAura.isInfinite() ? name
                    : name.copy().append(String.format(Locale.ROOT, " %d:%02d", totalSeconds / 60, totalSeconds % 60));
            cached = new EffectLine(totalSeconds, text);
            auraLineCache.put(activeAura.getAura(), cached);
        }
        return cached.text();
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
