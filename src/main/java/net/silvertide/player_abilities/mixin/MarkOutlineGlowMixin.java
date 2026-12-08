package net.silvertide.player_abilities.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.silvertide.player_abilities.client.MarkVisuals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MarkOutlineGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void playerAbilities$glowWhenMarkOutlineIsVisible(Entity entity, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (MarkVisuals.findVisibleOutlineColorRgb(entity).isPresent()) {
            callbackInfo.setReturnValue(true);
        }
    }
}
