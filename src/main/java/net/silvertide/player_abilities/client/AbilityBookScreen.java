package net.silvertide.player_abilities.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.Cooldown;
import net.silvertide.player_abilities.api.GatedAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.api.TriggeredAbility;
import net.silvertide.player_abilities.compat.irons_spellbooks.IronsSpellbooksCompat;
import net.silvertide.player_abilities.compat.structure_shield.StructureShieldCompat;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.api.client.AbilityClientAPI;
import net.silvertide.player_abilities.data.RequirementProgress;
import net.silvertide.player_abilities.item.AbilityBookItem;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class AbilityBookScreen extends Screen {
    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_PADDING = 10;
    private static final int ICON_SIZE = 16;
    private static final int ROW_GAP = 6;
    private static final int TAB_HEIGHT = 16;
    private static final int TAB_PADDING = 8;
    private static final int PANEL_BACKGROUND = 0xD8101018;
    private static final int PANEL_BORDER = 0xB04A4A5A;
    private static final int TAB_SELECTED_BG = 0xC03A3A4A;
    private static final int TAB_UNSELECTED_BG = 0x80181820;
    private static final int HEADER_COLOR = 0xFF50C8B4;
    private static final int TEXT_PRIMARY = 0xFFFFFF;
    private static final int TEXT_MUTED = 0xA0A0B0;
    private static final int STATUS_PENDING = 0xFFCC66;
    private static final int TOOLTIP_WIDTH = 180;
    private static final int ABSENT_PROGRESS_FIELD = 0xFFFFF;
    private static final Component PASSIVE_ON = Component.translatable("gui.player_abilities.passive_on");
    private static final Component PASSIVE_OFF = Component.translatable("gui.player_abilities.passive_off");
    private static final int TOGGLE_PADDING = 5;
    private static final int TOGGLE_HOVER_INFLATE = 2;
    private static final int TOGGLE_ON_BG = 0x66269626;
    private static final int TOGGLE_ON_BG_HOVER = 0xEE7BE07B;
    private static final int TOGGLE_ON_BORDER = 0xFF3DA53D;
    private static final int TOGGLE_ON_BORDER_HOVER = 0xFFC2FFC2;
    private static final int TOGGLE_OFF_BG = 0x66363640;
    private static final int TOGGLE_OFF_BG_HOVER = 0xEE72727E;
    private static final int TOGGLE_OFF_BORDER = 0xFF6A6A78;
    private static final int TOGGLE_OFF_BORDER_HOVER = 0xFFC8C8D6;
    private static final int TOGGLE_TEXT_ON = 0xFFFFFFFF;
    private static final int TOGGLE_TEXT_OFF = 0xFFC0C0C8;
    private static final int PIN_MARKER_COLOR = 0xFF50C8B4;
    private static final int PIN_MARKER_WIDTH = 2;

    private enum Tab {
        ACTIVE(ActiveAbility.class, "gui.player_abilities.section_active"),
        PASSIVE(PassiveAbility.class, "gui.player_abilities.section_passive"),
        TRIGGERED(TriggeredAbility.class, "gui.player_abilities.section_triggered");

        private final Class<? extends Ability> kind;
        private final String labelKey;

        Tab(Class<? extends Ability> kind, String labelKey) {
            this.kind = kind;
            this.labelKey = labelKey;
        }
    }

    private record TabButton(Tab tab, Component label, int leftX, int rightX) {
    }

    private record StatusLine(long key, int availableCharges, String text) {
    }

    private sealed interface Row {
        record Header(Component title) implements Row {
        }

        record Entry(Ability ability, int level) implements Row {
        }
    }

    private final AbilityData abilityData;
    private final List<TabButton> tabButtons = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private final Map<GatedAbility, StatusLine> statusCache = new HashMap<>();
    private Row.Entry lastTooltipEntry;
    private List<FormattedCharSequence> lastTooltipLines = List.of();
    private Map<Ability, Integer> grantedLevels = Map.of();
    private int selectedTab;
    private double scrollOffset;
    private int contentHeight;
    private int panelX;
    private int panelTop;
    private int panelBottom;
    private int tabTop;
    private int contentTop;

    public AbilityBookScreen(LocalPlayer player) {
        super(Component.translatable("gui.player_abilities.book_title"));
        this.abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
    }

    @Override
    protected void init() {
        panelX = (width - PANEL_WIDTH) / 2;
        panelTop = 24;
        panelBottom = height - 24;
        tabTop = panelTop + PANEL_PADDING;
        contentTop = tabTop + TAB_HEIGHT + 4;
        grantedLevels = abilityData.getGrantedLevels();
        tabButtons.clear();
        int tabX = panelX + PANEL_PADDING;
        for (Tab tab : Tab.values()) {
            if (grantedLevels.keySet().stream().noneMatch(tab.kind::isInstance)) {
                continue;
            }
            Component label = Component.translatable(tab.labelKey);
            int tabWidth = font.width(label) + TAB_PADDING * 2;
            tabButtons.add(new TabButton(tab, label, tabX, tabX + tabWidth));
            tabX += tabWidth + 2;
        }
        selectedTab = Mth.clamp(selectedTab, 0, Math.max(0, tabButtons.size() - 1));
        buildRows();
    }

    private void buildRows() {
        rows.clear();
        statusCache.clear();
        lastTooltipEntry = null;
        lastTooltipLines = List.of();
        scrollOffset = 0;
        if (tabButtons.isEmpty()) {
            contentHeight = 0;
            return;
        }
        Tab tab = tabButtons.get(selectedTab).tab();
        Map<ResourceLocation, List<Map.Entry<Ability, Integer>>> byCategory = new HashMap<>();
        grantedLevels.entrySet().stream()
                .filter(entry -> tab.kind.isInstance(entry.getKey()))
                .forEach(entry -> byCategory
                        .computeIfAbsent(AbilityConfigs.category(entry.getKey()), key -> new ArrayList<>())
                        .add(entry));
        List<ResourceLocation> categories = new ArrayList<>(byCategory.keySet());
        categories.sort(Comparator.comparing(AbilityIcons::categoryLabel, String.CASE_INSENSITIVE_ORDER));
        for (ResourceLocation category : categories) {
            rows.add(new Row.Header(Component.literal(AbilityIcons.categoryLabel(category))));
            List<Map.Entry<Ability, Integer>> entries = byCategory.get(category);
            entries.sort(Comparator.comparing(entry -> AbilityIcons.name(entry.getKey()).getString(),
                    String.CASE_INSENSITIVE_ORDER));
            for (Map.Entry<Ability, Integer> entry : entries) {
                rows.add(new Row.Entry(entry.getKey(), entry.getValue()));
            }
        }
        contentHeight = rows.stream().mapToInt(this::rowHeight).sum();
    }

    private int rowHeight(Row row) {
        if (row instanceof Row.Header) {
            return font.lineHeight + 8;
        }
        return Math.max(ICON_SIZE, font.lineHeight) + ROW_GAP;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        guiGraphics.fill(panelX - 1, panelTop - 1, panelX + PANEL_WIDTH + 1, panelBottom + 1, PANEL_BORDER);
        guiGraphics.fill(panelX, panelTop, panelX + PANEL_WIDTH, panelBottom, PANEL_BACKGROUND);
        guiGraphics.drawCenteredString(font, title, width / 2, panelTop - 14, TEXT_PRIMARY);
        if (tabButtons.isEmpty()) {
            guiGraphics.drawCenteredString(font, AbilityIcons.NO_ABILITIES,
                    width / 2, (panelTop + panelBottom) / 2, TEXT_MUTED);
            return;
        }
        for (int i = 0; i < tabButtons.size(); i++) {
            TabButton tabButton = tabButtons.get(i);
            boolean selected = i == selectedTab;
            guiGraphics.fill(tabButton.leftX(), tabTop, tabButton.rightX(), tabTop + TAB_HEIGHT,
                    selected ? TAB_SELECTED_BG : TAB_UNSELECTED_BG);
            guiGraphics.drawCenteredString(font, tabButton.label(),
                    (tabButton.leftX() + tabButton.rightX()) / 2, tabTop + (TAB_HEIGHT - font.lineHeight) / 2 + 1,
                    selected ? TEXT_PRIMARY : TEXT_MUTED);
        }
        int viewBottom = panelBottom - PANEL_PADDING;
        int viewHeight = viewBottom - contentTop;
        scrollOffset = Mth.clamp(scrollOffset, 0, Math.max(0, contentHeight - viewHeight));
        guiGraphics.enableScissor(panelX, contentTop, panelX + PANEL_WIDTH, viewBottom);
        int rowY = contentTop - (int) scrollOffset;
        Row.Entry hoveredEntry = null;
        for (Row row : rows) {
            int rowHeight = rowHeight(row);
            if (rowY + rowHeight >= contentTop && rowY <= viewBottom) {
                boolean rowHovered = row instanceof Row.Entry && mouseX >= panelX && mouseX <= panelX + PANEL_WIDTH
                        && mouseY >= Math.max(rowY, contentTop) && mouseY < Math.min(rowY + rowHeight, viewBottom);
                renderRow(guiGraphics, row, panelX + PANEL_PADDING, rowY, rowHovered);
                if (rowHovered) {
                    hoveredEntry = (Row.Entry) row;
                }
            }
            rowY += rowHeight;
        }
        guiGraphics.disableScissor();
        if (hoveredEntry != lastTooltipEntry) {
            lastTooltipEntry = hoveredEntry;
            lastTooltipLines = hoveredEntry == null ? List.of() : buildTooltip(hoveredEntry);
        }
        if (hoveredEntry != null) {
            guiGraphics.renderTooltip(font, lastTooltipLines, mouseX, mouseY);
        }
    }

    private List<FormattedCharSequence> buildTooltip(Row.Entry entry) {
        Ability ability = entry.ability();
        int level = entry.level();
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(AbilityIcons.nameWithLevel(ability, level).getVisualOrderText());
        AbilityIcons.description(ability).ifPresent(description ->
                lines.addAll(font.split(description.copy().withStyle(ChatFormatting.GRAY), TOOLTIP_WIDTH)));
        lines.add(Component.translatable("gui.player_abilities.tooltip_level",
                        level, AbilityConfigs.maxLevel(ability))
                .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        lines.add(Component.translatable(AbilityBookItem.kindTranslationKey(ability)).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        lines.add(Component.literal(AbilityIcons.categoryLabel(AbilityConfigs.category(ability)))
                .withStyle(ChatFormatting.AQUA).getVisualOrderText());
        ChatFormatting restrictionStyle = abilityData.isOffHere(ability) ? ChatFormatting.RED : ChatFormatting.DARK_GRAY;
        if (AbilityConfigs.isDisabledInAdventureMode(ability)) {
            lines.add(Component.translatable("gui.player_abilities.tooltip_disabled_in_adventure_mode")
                    .withStyle(restrictionStyle).getVisualOrderText());
        }
        if (AbilityConfigs.isDisabledInProtectedStructures(ability) && StructureShieldCompat.isLoaded()) {
            lines.add(Component.translatable("gui.player_abilities.tooltip_disabled_in_protected_structures")
                    .withStyle(restrictionStyle).getVisualOrderText());
        }
        if (ability instanceof PassiveAbility passive && !abilityData.isOffHere(passive)) {
            lines.add(Component.translatable(AbilityConfigs.playerToggleable(passive)
                            ? "gui.player_abilities.tooltip_toggle_hint" : "gui.player_abilities.tooltip_not_toggleable")
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
        if (ability instanceof ActiveAbility active) {
            lines.add(pinHint(active).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
        if (ability instanceof GatedAbility gated) {
            int cooldownTicks = AbilityConfigs.cooldownTicks(gated, level);
            if (cooldownTicks > 0) {
                lines.add(Component.translatable("gui.player_abilities.tooltip_cooldown",
                        AbilityIcons.formatCooldown(cooldownTicks)).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                int maxCharges = abilityData.getMaxCharges(gated);
                if (maxCharges > 1) {
                    lines.add(Component.translatable("gui.player_abilities.tooltip_charges", maxCharges)
                            .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                }
            }
            int killRequirement = AbilityConfigs.killRequirement(gated, level);
            if (killRequirement > 0) {
                lines.add(Component.translatable("gui.player_abilities.tooltip_kill_requirement", killRequirement)
                        .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
            }
            float damageRequirement = AbilityConfigs.damageTakenRequirement(gated, level);
            if (damageRequirement > 0) {
                lines.add(Component.translatable("gui.player_abilities.tooltip_damage_requirement", (int) damageRequirement)
                        .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
            }
            AbilityConfigs.resourceCost(gated, level).ifPresent(cost -> addResourceCostLines(lines, cost));
            int manaCost = AbilityConfigs.manaCost(gated, level);
            if (manaCost > 0 && IronsSpellbooksCompat.isLoaded()) {
                lines.add(Component.translatable("gui.player_abilities.tooltip_mana_cost", manaCost)
                        .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
            }
        }
        return lines;
    }

    private MutableComponent pinHint(ActiveAbility active) {
        if (abilityData.isPinned(active)) {
            return Component.translatable("gui.player_abilities.tooltip_unpin_hint");
        }
        if (abilityData.getPinned().size() >= AbilityData.MAX_PINNED_ABILITIES) {
            return Component.translatable("gui.player_abilities.tooltip_pins_full", AbilityData.MAX_PINNED_ABILITIES);
        }
        return Component.translatable("gui.player_abilities.tooltip_pin_hint");
    }

    private static void addResourceCostLines(List<FormattedCharSequence> lines, AbilityResourceCost cost) {
        Component resourceName = Component.translatable(cost.holder().getDescriptionId());
        if (!cost.required().isNone() && !cost.required().equals(cost.consumed())) {
            lines.add(Component.translatable("gui.player_abilities.tooltip_resource_required",
                    formatResourceAmount(cost.required()), resourceName).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
        if (!cost.consumed().isNone()) {
            lines.add(Component.translatable("gui.player_abilities.tooltip_resource_consumed",
                    formatResourceAmount(cost.consumed()), resourceName).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        }
    }

    private static String formatResourceAmount(AbilityResourceAmount amount) {
        return amount.maxValueFraction() > 0 ? Math.round(amount.maxValueFraction() * 100) + "%"
                : String.valueOf(amount.flatValue());
    }

    private void renderRow(GuiGraphics guiGraphics, Row row, int rowX, int rowY, boolean hovered) {
        if (row instanceof Row.Header header) {
            guiGraphics.drawString(font, header.title(), rowX, rowY + 4, HEADER_COLOR);
            return;
        }
        Row.Entry entry = (Row.Entry) row;
        int rowRight = rowX + PANEL_WIDTH - PANEL_PADDING * 2;
        AbilityIcons.render(guiGraphics, font, entry.ability(), rowX, rowY, ICON_SIZE);
        if (entry.ability() instanceof ActiveAbility active && abilityData.isPinned(active)) {
            guiGraphics.fill(rowX - PIN_MARKER_WIDTH - 2, rowY, rowX - 2, rowY + ICON_SIZE, PIN_MARKER_COLOR);
        }
        int textX = rowX + ICON_SIZE + 6;
        guiGraphics.drawString(font, AbilityIcons.nameWithLevel(entry.ability(), entry.level()), textX, rowY + 4, TEXT_PRIMARY);
        if (entry.ability() instanceof GatedAbility gated) {
            String status = statusText(gated, entry.level());
            if (abilityData.isOffHere(gated)) {
                guiGraphics.drawString(font, AbilityIcons.DISABLED, rowRight - font.width(AbilityIcons.DISABLED), rowY + 4, TEXT_MUTED);
            } else if (status.isEmpty()) {
                guiGraphics.drawString(font, AbilityIcons.READY, rowRight - font.width(AbilityIcons.READY), rowY + 4, TEXT_MUTED);
            } else {
                guiGraphics.drawString(font, status, rowRight - font.width(status), rowY + 4, STATUS_PENDING);
            }
        } else if (entry.ability() instanceof PassiveAbility passive) {
            renderToggle(guiGraphics, passive, rowRight, rowY, hovered && canToggleByHand(passive));
        }
    }

    private boolean canToggleByHand(PassiveAbility passive) {
        return AbilityConfigs.playerToggleable(passive) && !abilityData.isOffHere(passive);
    }

    private void renderToggle(GuiGraphics guiGraphics, PassiveAbility passive, int rowRight, int rowY, boolean hovered) {
        boolean on = !abilityData.isSwitchedOff(passive);
        Component label = on ? PASSIVE_ON : PASSIVE_OFF;
        int inflate = hovered ? TOGGLE_HOVER_INFLATE : 0;
        int pillRight = rowRight + inflate;
        int pillLeft = rowRight - (font.width(label) + TOGGLE_PADDING * 2) - inflate;
        int pillTop = rowY + 1 - inflate;
        int pillBottom = rowY + 1 + font.lineHeight + 3 + inflate;
        int border = on
                ? (hovered ? TOGGLE_ON_BORDER_HOVER : TOGGLE_ON_BORDER)
                : (hovered ? TOGGLE_OFF_BORDER_HOVER : TOGGLE_OFF_BORDER);
        int fill = on
                ? (hovered ? TOGGLE_ON_BG_HOVER : TOGGLE_ON_BG)
                : (hovered ? TOGGLE_OFF_BG_HOVER : TOGGLE_OFF_BG);
        guiGraphics.fill(pillLeft - 1, pillTop - 1, pillRight + 1, pillBottom + 1, border);
        guiGraphics.fill(pillLeft, pillTop, pillRight, pillBottom, fill);
        guiGraphics.drawCenteredString(font, label, (pillLeft + pillRight) / 2, rowY + 3,
                on ? TOGGLE_TEXT_ON : TOGGLE_TEXT_OFF);
    }

    private static long packStatusCacheKey(int cooldownSeconds, @Nullable RequirementProgress progress) {
        long killsField = progress == null ? ABSENT_PROGRESS_FIELD : progress.getKills() & ABSENT_PROGRESS_FIELD;
        long damageField = progress == null ? ABSENT_PROGRESS_FIELD : (int) progress.getDamageTaken() & ABSENT_PROGRESS_FIELD;
        return (long) cooldownSeconds << 41 | killsField << 20 | damageField;
    }

    private String statusText(GatedAbility ability, int level) {
        Cooldown cooldown = abilityData.getCooldown(ability).orElse(null);
        int cooldownSeconds = cooldown == null ? 0 : Mth.ceil(cooldown.remainingTicks() / 20.0f);
        RequirementProgress progress = abilityData.getRequirementProgress(ability).orElse(null);
        long key = packStatusCacheKey(cooldownSeconds, progress);
        int availableCharges = cooldown == null ? 0 : cooldown.availableCharges();
        StatusLine cached = statusCache.get(ability);
        if (cached == null || cached.key() != key || cached.availableCharges() != availableCharges) {
            StringBuilder status = new StringBuilder();
            if (cooldownSeconds > 0) {
                status.append(AbilityIcons.cooldownStatus(cooldown));
            }
            if (progress != null) {
                String fragment = AbilityIcons.requirementFragment(progress,
                        AbilityConfigs.killRequirement(ability, level),
                        AbilityConfigs.damageTakenRequirement(ability, level));
                if (!fragment.isEmpty()) {
                    if (!status.isEmpty()) {
                        status.append(' ');
                    }
                    status.append(fragment);
                }
            }
            cached = new StatusLine(key, availableCharges, status.toString());
            statusCache.put(ability, cached);
        }
        return cached.text();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && lastTooltipEntry != null && lastTooltipEntry.ability() instanceof PassiveAbility passive
                && canToggleByHand(passive)) {
            AbilityClientAPI.togglePassive(passive);
            return true;
        }
        if (button == 0 && lastTooltipEntry != null && lastTooltipEntry.ability() instanceof ActiveAbility active) {
            AbilityClientAPI.togglePinned(active);
            lastTooltipLines = buildTooltip(lastTooltipEntry);
            return true;
        }
        if (button == 0 && mouseY >= tabTop && mouseY <= tabTop + TAB_HEIGHT) {
            for (int i = 0; i < tabButtons.size(); i++) {
                TabButton tabButton = tabButtons.get(i);
                if (mouseX >= tabButton.leftX() && mouseX <= tabButton.rightX()) {
                    if (i != selectedTab) {
                        selectedTab = i;
                        buildRows();
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollOffset -= scrollY * (font.lineHeight + 1) * 3;
        return true;
    }
}
