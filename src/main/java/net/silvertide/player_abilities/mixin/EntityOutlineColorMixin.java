package net.silvertide.player_abilities.mixin;

import net.minecraft.world.entity.Entity;
import net.silvertide.player_abilities.client.EntityOutlineColors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityOutlineColorMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void playerAbilities$useSelectionOrMarkColorWhenOutlineIsVisible(CallbackInfoReturnable<Integer> callbackInfo) {
        Entity self = (Entity) (Object) this;
        if (self.level().isClientSide) {
            int outlineColorRgb = EntityOutlineColors.findSelectionOrMarkColorRgb(self);
            if (outlineColorRgb != EntityOutlineColors.NO_OUTLINE_COLOR) {
                callbackInfo.setReturnValue(outlineColorRgb);
            }
        }
    }
}
