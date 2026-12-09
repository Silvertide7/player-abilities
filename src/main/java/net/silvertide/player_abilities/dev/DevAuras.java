package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.aura.Aura;
import net.silvertide.player_abilities.api.aura.AuraAPI;
import net.silvertide.player_abilities.api.aura.AuraRegistry;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevAuras {
    static final Aura RALLYING = new RallyingAura();
    static final Aura DREAD = new DreadAura();
    static final Aura ENTER_LEAVE_RECORDING = new EnterLeaveRecordingAura(false);
    static final Aura SELF_STOPPING_ENTER_LEAVE_RECORDING = new EnterLeaveRecordingAura(true);
    static final Aura SELF_REFRESHING = new SelfRefreshingAura();
    static final Aura THROWING = new ThrowingAura();
    static final Aura IRON_STANCE = new StanceAura(0xB0B0B0);
    static final Aura SWIFT_STANCE = new StanceAura(0x40E070);
    static final Aura WAR_CRY = new StanceAura(0xFF6020);
    static final Aura BERSERK_STANCE = new StanceAura(0xE02020);
    private static final int DREAD_DURATION_TICKS = 200;

    private DevAuras() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(AuraRegistry.AURA_REGISTRY_KEY, helper -> {
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "rallying"), RALLYING);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "dread"), DREAD);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "enter_leave_recording"),
                    ENTER_LEAVE_RECORDING);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE,
                    "self_stopping_enter_leave_recording"), SELF_STOPPING_ENTER_LEAVE_RECORDING);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "self_refreshing"),
                    SELF_REFRESHING);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "throwing"), THROWING);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "iron_stance"), IRON_STANCE);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "swift_stance"), SWIFT_STANCE);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "war_cry"), WAR_CRY);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "berserk_stance"), BERSERK_STANCE);
        });
    }

    @SubscribeEvent
    public static void onUseAuraItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer owner)) {
            return;
        }
        ItemStack usedItem = event.getItemStack();
        if (usedItem.is(Items.GLOWSTONE_DUST)) {
            if (!AuraAPI.stop(owner, RALLYING)) {
                AuraAPI.start(owner, RALLYING, AuraAPI.INFINITE_DURATION, AbilityAPI.MIN_LEVEL);
            }
        } else if (usedItem.is(Items.REDSTONE)) {
            AuraAPI.start(owner, DREAD, DREAD_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        }
    }
}
