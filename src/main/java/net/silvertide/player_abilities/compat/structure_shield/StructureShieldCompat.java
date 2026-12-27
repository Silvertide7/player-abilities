package net.silvertide.player_abilities.compat.structure_shield;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import net.silvertide.structure_shield.util.StructureShieldUtil;

public final class StructureShieldCompat {
    private static final boolean IS_LOADED = ModList.get().isLoaded("structure_shield");

    private StructureShieldCompat() {
    }

    public static boolean isLoaded() {
        return IS_LOADED;
    }

    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        return IS_LOADED && LoadedOnlyWithStructureShield.isProtected(level, pos);
    }

    private static final class LoadedOnlyWithStructureShield {
        private static boolean isProtected(ServerLevel level, BlockPos pos) {
            return StructureShieldUtil.isProtectedPosition(level, pos);
        }
    }
}
