package net.silvertide.player_abilities.compat.player_animator;

import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;
import net.silvertide.player_abilities.PlayerAbilities;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

public final class PlayerAnimatorCompat {
    private static final boolean IS_LOADED = ModList.get().isLoaded("playeranimator");

    private PlayerAnimatorCompat() {
    }

    public static void playAnimation(Entity abilityUser, ResourceLocation animationId) {
        if (IS_LOADED) {
            LoadedOnlyWithPlayerAnimator.playAnimation(abilityUser, animationId);
        }
    }

    public static void stopAnimation(Entity abilityUser) {
        if (IS_LOADED) {
            LoadedOnlyWithPlayerAnimator.stopAnimation(abilityUser);
        }
    }

    private static final class LoadedOnlyWithPlayerAnimator {
        private static final ResourceLocation ABILITY_ANIMATION_LAYER = PlayerAbilities.id("ability_animation");
        private static final int LAYER_PRIORITY_ABOVE_IRONS_SPELL_ANIMATIONS = 43;
        private static final int FADE_TICKS = 3;
        private static final boolean FADES_IN_FROM_NO_ANIMATION = true;
        private static final Set<ResourceLocation> UNKNOWN_ANIMATION_IDS_ALREADY_LOGGED = new HashSet<>();

        private static void playAnimation(Entity abilityUser, ResourceLocation animationId) {
            Optional<IAnimation> animation = keyframeAnimationOf(animationId);
            if (animation.isEmpty() && UNKNOWN_ANIMATION_IDS_ALREADY_LOGGED.add(animationId)) {
                PlayerAbilities.LOGGER.warn("Unknown ability animation {}; playing none", animationId);
            }
            fadeTo(abilityUser, animation.orElse(null));
        }

        private static void stopAnimation(Entity abilityUser) {
            fadeTo(abilityUser, null);
        }

        private static void fadeTo(Entity abilityUser, @Nullable IAnimation animation) {
            if (abilityUser instanceof AbstractClientPlayer player) {
                abilityAnimationLayer(player).replaceAnimationWithFade(
                        AbstractFadeModifier.standardFadeIn(FADE_TICKS, Ease.INOUTSINE), animation, FADES_IN_FROM_NO_ANIMATION);
            }
        }

        private static Optional<IAnimation> keyframeAnimationOf(ResourceLocation animationId) {
            if (!(PlayerAnimationRegistry.getAnimation(animationId) instanceof KeyframeAnimation keyframes)) {
                return Optional.empty();
            }
            return Optional.of(new KeyframeAnimationPlayer(keyframes)
                    .setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL)
                    .setFirstPersonConfiguration(new FirstPersonConfiguration(true, true, true, true)));
        }

        @SuppressWarnings("unchecked")
        private static ModifierLayer<IAnimation> abilityAnimationLayer(AbstractClientPlayer player) {
            PlayerAnimationAccess.PlayerAssociatedAnimationData layersOfPlayer = PlayerAnimationAccess.getPlayerAssociatedData(player);
            if (layersOfPlayer.get(ABILITY_ANIMATION_LAYER) instanceof ModifierLayer<?> existingLayer) {
                return (ModifierLayer<IAnimation>) existingLayer;
            }
            ModifierLayer<IAnimation> newLayer = new ModifierLayer<>();
            PlayerAnimationAccess.getPlayerAnimLayer(player).addAnimLayer(LAYER_PRIORITY_ABOVE_IRONS_SPELL_ANIMATIONS, newLayer);
            layersOfPlayer.set(ABILITY_ANIMATION_LAYER, newLayer);
            return newLayer;
        }
    }
}
