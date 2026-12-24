package net.silvertide.player_abilities.network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.config.AbilityConfigs;
import net.silvertide.player_abilities.data.AbilityAttachments;
import net.silvertide.player_abilities.data.AbilityData;

public final class ServerPayloadHandlers {
    private ServerPayloadHandlers() {
    }

    public static void handleUse(UseAbilityPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        AbilityAPI.releaseUse(player);
        if (payload.quickCastAbilityId().isEmpty()) {
            AbilityAPI.use(player);
        } else {
            payload.quickCastAbilityId().flatMap(AbilityRegistry::getActive)
                    .ifPresent(active -> AbilityAPI.use(player, active));
        }
    }

    public static void handleReleaseUse(ReleaseUsePayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) {
            AbilityAPI.releaseUse(player);
        }
    }

    public static void handleSetPinned(SetPinnedPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        AbilityRegistry.getActive(payload.abilityId())
                .filter(abilityData::isGranted)
                .ifPresent(active -> {
                    if (payload.pinPosition() == SetPinnedPayload.UNPIN) {
                        abilityData.unpin(active);
                    } else {
                        abilityData.movePin(active, Math.max(0, payload.pinPosition()));
                    }
                });
        AbilitySync.syncAbilities(player);
    }

    public static void handleTogglePassive(TogglePassivePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        AbilityRegistry.getPassive(payload.abilityId())
                .filter(abilityData::isGranted)
                .filter(AbilityConfigs::playerToggleable)
                .filter(passive -> !abilityData.isOffInAdventureMode(passive))
                .ifPresent(passive -> AbilityAPI.setPassiveEnabled(player, passive, abilityData.isPassiveDisabled(passive)));
    }

    public static void handleSelect(SelectAbilityPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        AbilityData abilityData = player.getData(AbilityAttachments.ABILITY_DATA);
        AbilityRegistry.getActive(payload.abilityId())
                .filter(abilityData::isGranted)
                .ifPresentOrElse(active -> {
                    AbilityAPI.cancelUse(player);
                    abilityData.setSelected(active);
                    AbilitySync.syncAbilities(player);
                }, () -> AbilitySync.syncAbilities(player));
    }
}
