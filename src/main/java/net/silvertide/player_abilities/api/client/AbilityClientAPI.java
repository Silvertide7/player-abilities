package net.silvertide.player_abilities.api.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.PassiveAbility;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;
import net.silvertide.player_abilities.network.ReleaseUsePayload;
import net.silvertide.player_abilities.network.SetPinnedPayload;
import net.silvertide.player_abilities.network.UseAbilityPayload;
import net.silvertide.player_abilities.network.SelectAbilityPayload;
import net.silvertide.player_abilities.network.TogglePassivePayload;

import java.util.Optional;

public final class AbilityClientAPI {
    private AbilityClientAPI() {
    }

    public static void select(ActiveAbility ability) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        player.getData(AbilityAttachments.ABILITY_DATA).setSelected(ability);
        PacketDistributor.sendToServer(new SelectAbilityPayload(ability.getId()));
    }

    public static void use() {
        PacketDistributor.sendToServer(new UseAbilityPayload(Optional.empty()));
    }

    public static void use(ActiveAbility ability) {
        PacketDistributor.sendToServer(new UseAbilityPayload(Optional.of(ability.getId())));
    }

    public static void releaseUse() {
        PacketDistributor.sendToServer(ReleaseUsePayload.INSTANCE);
    }

    public static void togglePinned(ActiveAbility ability) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        if (abilityData.isPinned(ability)) {
            abilityData.unpin(ability);
            PacketDistributor.sendToServer(new SetPinnedPayload(ability.getId(), SetPinnedPayload.UNPIN));
        } else {
            movePin(ability, AbilityData.MAX_PINNED_ABILITIES);
        }
    }

    public static void movePin(ActiveAbility ability, int pinPosition) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        if (!player.getData(AbilityAttachments.ABILITY_DATA).movePin(ability, pinPosition)) {
            player.displayClientMessage(Component.translatable("message.player_abilities.pins_full",
                    AbilityData.MAX_PINNED_ABILITIES), true);
            return;
        }
        PacketDistributor.sendToServer(new SetPinnedPayload(ability.getId(), pinPosition));
    }

    public static void togglePassive(PassiveAbility passive) {
        PacketDistributor.sendToServer(new TogglePassivePayload(passive.getId()));
    }
}
