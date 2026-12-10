package net.silvertide.player_abilities.event;

import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.attribute.UseMovementModifiers;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class UseMovementHandler {
    private UseMovementHandler() {
    }

    @SubscribeEvent
    public static void cancelJumpWhileFrozen(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof Player player
                && player.getAttributes().hasModifier(Attributes.JUMP_STRENGTH, UseMovementModifiers.MODIFIER_ID)) {
            player.setDeltaMovement(Vec3.ZERO);
        }
    }
}
