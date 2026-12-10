package net.silvertide.player_abilities.attribute;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.UseMovement;

public final class UseMovementModifiers {
    public static final ResourceLocation MODIFIER_ID = PlayerAbilities.id("use_movement");
    private static final double FULL_REMOVAL_MULTIPLIER = -1.0;

    private UseMovementModifiers() {
    }

    public static void apply(ServerPlayer player, UseMovement movement) {
        remove(player);
        if (movement.speedMultiplier() < 1.0) {
            addTransient(player, Attributes.MOVEMENT_SPEED, movement.speedMultiplier() - 1.0);
        }
        if (movement.jumpDisabled()) {
            addTransient(player, Attributes.JUMP_STRENGTH, FULL_REMOVAL_MULTIPLIER);
        }
    }

    public static void remove(ServerPlayer player) {
        AbilityAttributeModifiers.removeIfPresent(player, Attributes.MOVEMENT_SPEED, MODIFIER_ID);
        AbilityAttributeModifiers.removeIfPresent(player, Attributes.JUMP_STRENGTH, MODIFIER_ID);
    }

    private static void addTransient(ServerPlayer player, Holder<Attribute> attribute, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.addTransientModifier(new AttributeModifier(MODIFIER_ID, amount,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
