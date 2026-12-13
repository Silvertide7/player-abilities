package net.silvertide.player_abilities.client;

import net.minecraft.world.entity.Entity;

import java.util.Optional;

public final class EntityOutlineColors {
    private EntityOutlineColors() {
    }

    public static Optional<Integer> findSelectionOrMarkColorRgb(Entity entity) {
        return SelectionVisuals.findSelectedEntityColorRgb(entity)
                .or(() -> MarkVisuals.findVisibleOutlineColorRgb(entity));
    }
}
