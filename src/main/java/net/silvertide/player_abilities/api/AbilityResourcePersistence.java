package net.silvertide.player_abilities.api;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum AbilityResourcePersistence implements StringRepresentable {
    NONE("none"),
    LOGOUT("logout"),
    LOGOUT_AND_DEATH("logout_and_death");

    public static final Codec<AbilityResourcePersistence> CODEC = StringRepresentable.fromEnum(AbilityResourcePersistence::values);

    private final String configName;

    AbilityResourcePersistence(String configName) {
        this.configName = configName;
    }

    public boolean survivesLogout() {
        return this != NONE;
    }

    public boolean survivesDeath() {
        return this == LOGOUT_AND_DEATH;
    }

    @Override
    public String getSerializedName() {
        return configName;
    }
}
