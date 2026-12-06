package net.silvertide.player_abilities.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.client.AbilityClientAPI;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID, value = Dist.CLIENT)
public final class ClientAbilityInput {

    private static final Set<KeyMapping> heldUseKeys = new HashSet<>();
    @Nullable
    private static KeyMapping keyHoldingCurrentUse;
    private static boolean suppressWheelUntilKeyReleased;

    private ClientAbilityInput() {
    }

    public static void suppressWheelReopenUntilKeyReleased() {
        suppressWheelUntilKeyReleased = isWheelBindPhysicallyDown();
    }

    private static boolean isWheelBindPhysicallyDown() {
        InputConstants.Key key = AbilityKeyMappings.WHEEL.getKey();
        if (key.equals(InputConstants.UNKNOWN)) {
            return false;
        }
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return InputConstants.isKeyDown(window, key.getValue());
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            heldUseKeys.clear();
            keyHoldingCurrentUse = null;
            return;
        }
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        useOnPressAndReleaseOnLetGo(AbilityKeyMappings.USE, () -> {
            AbilityClientAPI.use();
            return true;
        });
        for (int pinSlot = 0; pinSlot < AbilityKeyMappings.QUICK_CAST.size(); pinSlot++) {
            int quickCastSlot = pinSlot;
            useOnPressAndReleaseOnLetGo(AbilityKeyMappings.QUICK_CAST.get(pinSlot),
                    () -> usePinnedInSlot(abilityData, quickCastSlot));
        }
        while (AbilityKeyMappings.CYCLE.consumeClick()) {
            selectNext(abilityData);
        }
        if (suppressWheelUntilKeyReleased) {
            if (isWheelBindPhysicallyDown()) {
                while (AbilityKeyMappings.WHEEL.consumeClick()) {
                }
            } else {
                suppressWheelUntilKeyReleased = false;
            }
        }
        while (AbilityKeyMappings.WHEEL.consumeClick()) {
            if (Minecraft.getInstance().screen == null) {
                if (abilityData.getGrantedActives().isEmpty()) {
                    player.displayClientMessage(AbilityIcons.NO_ABILITIES, true);
                } else {
                    Minecraft.getInstance().setScreen(new AbilityWheelScreen(player));
                }
            }
        }
        while (AbilityKeyMappings.BOOK.consumeClick()) {
            if (Minecraft.getInstance().screen == null) {
                Minecraft.getInstance().setScreen(new AbilityBookScreen(player));
            }
        }
    }

    private static void useOnPressAndReleaseOnLetGo(KeyMapping useKey, BooleanSupplier sendUse) {
        boolean clicked = false;
        while (useKey.consumeClick()) {
            clicked = true;
        }
        boolean wasHeld = heldUseKeys.contains(useKey);
        boolean pressedThisTick = clicked && !wasHeld;
        if (pressedThisTick && sendUse.getAsBoolean()) {
            keyHoldingCurrentUse = useKey;
        }
        if (useKey.isDown()) {
            heldUseKeys.add(useKey);
            return;
        }
        heldUseKeys.remove(useKey);
        if (keyHoldingCurrentUse == useKey) {
            keyHoldingCurrentUse = null;
            AbilityClientAPI.releaseUse();
        }
    }

    private static boolean usePinnedInSlot(AbilityData abilityData, int pinSlot) {
        List<ActiveAbility> pinned = abilityData.getPinned();
        if (pinSlot >= pinned.size()) {
            return false;
        }
        AbilityClientAPI.use(pinned.get(pinSlot));
        return true;
    }

    private static void selectNext(AbilityData abilityData) {
        List<ActiveAbility> pinned = abilityData.getPinned();
        List<ActiveAbility> cycled = pinned.isEmpty() ? abilityData.getGrantedActives() : pinned;
        if (cycled.isEmpty()) {
            return;
        }
        int currentIndex = abilityData.getSelected().map(cycled::indexOf).orElse(-1);
        AbilityClientAPI.select(cycled.get((currentIndex + 1) % cycled.size()));
    }
}
