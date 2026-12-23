package net.silvertide.player_abilities.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class AbilityClientConfig {
    public enum HudDisplay {
        ALWAYS,
        CONTEXTUAL,
        MINIMIZE,
        NEVER
    }

    public enum HudPosition {
        BOTTOM_LEFT,
        BOTTOM_RIGHT,
        TOP_LEFT,
        TOP_RIGHT;

        public boolean isRight() {
            return this == BOTTOM_RIGHT || this == TOP_RIGHT;
        }

        public boolean isTop() {
            return this == TOP_LEFT || this == TOP_RIGHT;
        }
    }

    public enum StatusDisplay {
        ALWAYS,
        WITH_HUD,
        OFF
    }

    public enum ResourcePosition {
        CROSSHAIR,
        HOTBAR,
        OFF
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue WHEEL_GROUP_BY_CATEGORY;
    public static final ModConfigSpec.EnumValue<HudDisplay> HUD_DISPLAY;
    public static final ModConfigSpec.EnumValue<HudPosition> HUD_POSITION;
    public static final ModConfigSpec.EnumValue<StatusDisplay> HUD_STATUS_DISPLAY;
    public static final ModConfigSpec.BooleanValue HUD_STATUS_LABELS;
    public static final ModConfigSpec.BooleanValue HUD_MESSAGE_BACKGROUND;
    public static final ModConfigSpec.EnumValue<ResourcePosition> RESOURCE_POSITION;
    public static final ModConfigSpec.IntValue KEPT_RESOURCE_IDLE_SECONDS_BEFORE_HIDING;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        WHEEL_GROUP_BY_CATEGORY = builder
                .comment("Group the ability wheel's pages by ability category (true) or page through all abilities in chunks (false).")
                .define("wheel_group_by_category", true);
        HUD_DISPLAY = builder
                .comment("Ability HUD visibility:",
                        "ALWAYS - always shown in full (icon, name, cooldown/status).",
                        "CONTEXTUAL - full HUD shown for 15s after selecting or using an ability, hidden otherwise.",
                        "MINIMIZE - full HUD for 15s after selecting or using an ability, then just the icon with its cooldown shading.",
                        "NEVER - hidden (the progress bar, ready notices, and ability messages still show).")
                .defineEnum("hud_display", HudDisplay.ALWAYS);
        HUD_POSITION = builder
                .comment("Screen corner for the ability HUD (selected ability, active effects, ready notices, messages).")
                .defineEnum("hud_position", HudPosition.BOTTOM_LEFT);
        HUD_STATUS_DISPLAY = builder
                .comment("Status icons in the ability HUD corner (active effects, auras, and abilities showing an indicator):",
                        "ALWAYS - stay on screen while the HUD is hidden by CONTEXTUAL or MINIMIZE, dropping into its corner and sliding back up when it returns. Still hidden when hud_display is NEVER.",
                        "WITH_HUD - shown only while the full ability HUD is shown.",
                        "OFF - never shown.")
                .defineEnum("hud_status_display", StatusDisplay.ALWAYS);
        HUD_STATUS_LABELS = builder
                .comment("Show the name and timer beside each status icon (true) or the icons alone (false).")
                .define("hud_status_labels", true);
        HUD_MESSAGE_BACKGROUND = builder
                .comment("Draw a faint dark background behind ability messages (true) or the text alone (false).")
                .define("hud_message_background", true);
        RESOURCE_POSITION = builder
                .comment("Where ability resource bars are drawn:",
                        "CROSSHAIR - centred just below the crosshair.",
                        "HOTBAR - centred above the hotbar, clear of the XP bar and the held item name.",
                        "OFF - hidden.")
                .defineEnum("resource_position", ResourcePosition.CROSSHAIR);
        KEPT_RESOURCE_IDLE_SECONDS_BEFORE_HIDING = builder
                .comment("Seconds a resource that is kept through logout stays on screen after it last changed or an ability tried to use or add to it.",
                        "0 keeps it on screen whenever it holds a value. Resources that are lost on logout are always shown while they hold a value.")
                .defineInRange("kept_resource_idle_seconds_before_hiding", 10, 0, 3600);
        SPEC = builder.build();
    }

    private AbilityClientConfig() {
    }
}
