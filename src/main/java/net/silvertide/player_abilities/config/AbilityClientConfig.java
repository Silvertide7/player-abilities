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

    public enum ResourcePosition {
        CROSSHAIR,
        HOTBAR,
        OFF
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue WHEEL_GROUP_BY_CATEGORY;
    public static final ModConfigSpec.EnumValue<HudDisplay> HUD_DISPLAY;
    public static final ModConfigSpec.EnumValue<HudPosition> HUD_POSITION;
    public static final ModConfigSpec.EnumValue<ResourcePosition> RESOURCE_POSITION;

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
                        "NEVER - hidden (the progress bar still shows while an ability is in use).")
                .defineEnum("hud_display", HudDisplay.ALWAYS);
        HUD_POSITION = builder
                .comment("Screen corner for the ability HUD (selected ability, active effects, ready notices).")
                .defineEnum("hud_position", HudPosition.BOTTOM_LEFT);
        RESOURCE_POSITION = builder
                .comment("Where ability resource bars are drawn:",
                        "CROSSHAIR - centred just below the crosshair.",
                        "HOTBAR - centred above the hotbar, clear of the XP bar and the held item name.",
                        "OFF - hidden.")
                .defineEnum("resource_position", ResourcePosition.CROSSHAIR);
        SPEC = builder.build();
    }

    private AbilityClientConfig() {
    }
}
