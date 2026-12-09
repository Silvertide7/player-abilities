package net.silvertide.player_abilities.dev;

import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraVisibility;

public final class StanceAura extends Aura {
    private static final double RADIUS_BLOCKS = 4;

    private final int colorRgb;

    StanceAura(int colorRgb) {
        this.colorRgb = colorRgb;
    }

    @Override
    public double getRadius(int level) {
        return RADIUS_BLOCKS;
    }

    @Override
    public int getColorRgb() {
        return colorRgb;
    }

    @Override
    public AuraVisibility getRingVisibility() {
        return AuraVisibility.OWNER_ONLY;
    }
}
