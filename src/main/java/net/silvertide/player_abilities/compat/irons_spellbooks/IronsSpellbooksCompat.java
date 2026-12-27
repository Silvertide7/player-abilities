package net.silvertide.player_abilities.compat.irons_spellbooks;

import io.redspace.ironsspellbooks.api.events.CounterSpellEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityUse;
import net.silvertide.player_abilities.api.ActiveAbility;
import net.silvertide.player_abilities.api.event.AbilityPerformEvent;
import net.silvertide.player_abilities.config.AbilityConfigs;

import java.util.Optional;

public final class IronsSpellbooksCompat {
    private static final boolean IS_LOADED = ModList.get().isLoaded("irons_spellbooks");

    private IronsSpellbooksCompat() {
    }

    public static void init() {
        if (IS_LOADED) {
            LoadedOnlyWithIronsSpellbooks.registerListeners();
        }
    }

    public static boolean isLoaded() {
        return IS_LOADED;
    }

    public static boolean hasMana(ServerPlayer player, int amount) {
        return !IS_LOADED || amount <= 0 || LoadedOnlyWithIronsSpellbooks.getMana(player) >= amount;
    }

    public static void spendMana(ServerPlayer player, int amount) {
        if (IS_LOADED && amount > 0) {
            LoadedOnlyWithIronsSpellbooks.spendMana(player, amount);
        }
    }

    private static final class LoadedOnlyWithIronsSpellbooks {
        private static void registerListeners() {
            NeoForge.EVENT_BUS.addListener(LoadedOnlyWithIronsSpellbooks::refuseAbilityWhileCastingASpell);
            NeoForge.EVENT_BUS.addListener(LoadedOnlyWithIronsSpellbooks::refuseSpellWhileUsingAnAbility);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LoadedOnlyWithIronsSpellbooks::cancelUseOfCounterspelledPlayer);
        }

        private static void refuseAbilityWhileCastingASpell(AbilityPerformEvent event) {
            if (event.getAbility() instanceof ActiveAbility && MagicData.getPlayerMagicData(event.getEntity()).isCasting()) {
                event.setCanceled(true);
                event.getEntity().displayClientMessage(Component.translatable("message.player_abilities.cannot_use_while_casting_spell",
                        Component.translatable(event.getAbility().getDescriptionId())), true);
            }
        }

        private static void refuseSpellWhileUsingAnAbility(SpellPreCastEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) {
                useStillInProgress(player).ifPresent(use -> {
                    event.setCanceled(true);
                    player.displayClientMessage(Component.translatable("message.player_abilities.cannot_cast_spell_while_using",
                            Component.translatable(use.getAbility().getDescriptionId())), true);
                });
            }
        }

        private static void cancelUseOfCounterspelledPlayer(CounterSpellEvent event) {
            if (event.target instanceof ServerPlayer player) {
                useStillInProgress(player).filter(use -> AbilityConfigs.canBeCountered(use.getAbility())).ifPresent(use -> {
                    AbilityAPI.cancelUse(player);
                    AbilityAPI.spendCharge(player, use.getAbility());
                    player.displayClientMessage(Component.translatable("message.player_abilities.use_countered",
                            Component.translatable(use.getAbility().getDescriptionId())), true);
                });
            }
        }

        private static Optional<AbilityUse> useStillInProgress(ServerPlayer player) {
            return AbilityAPI.getActiveUse(player).filter(use -> !use.isCompleting());
        }

        private static float getMana(ServerPlayer player) {
            return MagicData.getPlayerMagicData(player).getMana();
        }

        private static void spendMana(ServerPlayer player, int amount) {
            MagicData magicData = MagicData.getPlayerMagicData(player);
            magicData.setMana(Math.max(0, magicData.getMana() - amount));
            PacketDistributor.sendToPlayer(player, new SyncManaPacket(magicData));
        }
    }
}
