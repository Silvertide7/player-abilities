package net.silvertide.player_abilities.client;

import net.minecraft.world.entity.Entity;

public final class EntityOutlineColors {
    public static final int NO_OUTLINE_COLOR = -1;

    private EntityOutlineColors() {
    }

    public static int findSelectionOrMarkColorRgb(Entity entity) {
        int selectionColorRgb = SelectionVisuals.findSelectedEntityColorRgb(entity);
        return selectionColorRgb != NO_OUTLINE_COLOR ? selectionColorRgb : MarkVisuals.findVisibleOutlineColorRgb(entity);
    }
}
