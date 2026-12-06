package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.silvertide.player_abilities.api.AbilityUseType;
import net.silvertide.player_abilities.api.ActiveAbility;

public final class WheelTestAbility extends ActiveAbility {
    private final ResourceLocation category;
    private final AbilityUseType useType;
    private final int useTicks;
    private final int cooldownTicks;

    public WheelTestAbility(ResourceLocation category, AbilityUseType useType, int useTicks, int cooldownTicks) {
        this.category = category;
        this.useType = useType;
        this.useTicks = useTicks;
        this.cooldownTicks = cooldownTicks;
    }

    @Override
    public AbilityUseType getUseType() {
        return useType;
    }

    @Override
    public int getUseTicks(int level) {
        return useTicks;
    }

    @Override
    public int getCooldownTicks(int level) {
        return cooldownTicks;
    }

    @Override
    public boolean isInterruptedByDamage() {
        return false;
    }

    @Override
    public ResourceLocation getCategory() {
        return category;
    }
}
