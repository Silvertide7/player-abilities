package net.silvertide.player_abilities.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.silvertide.player_abilities.client.EntityOutlineColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class EntityOutlineGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void playerAbilities$glowWhenSelectionOrMarkOutlineIsVisible(Entity entity, CallbackInfoReturnable<Boolean> callbackInfo) {
        if (EntityOutlineColors.findSelectionOrMarkColorRgb(entity) != EntityOutlineColors.NO_OUTLINE_COLOR) {
            callbackInfo.setReturnValue(true);
        }
    }
}
