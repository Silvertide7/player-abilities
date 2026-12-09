package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.shield.Shield;
import net.silvertide.player_abilities.api.shield.ShieldAPI;
import net.silvertide.player_abilities.api.shield.ShieldEndReason;
import net.silvertide.player_abilities.api.shield.ShieldInstance;
import net.silvertide.player_abilities.api.shield.ShieldRegistry;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevShields {
    static final Shield WARD = new Shield() {
    };
    static final Shield FIRE_WARD = new Shield() {
        @Override
        public int getColorRgb() {
            return 0xFF8C1A;
        }

        @Override
        public boolean canAbsorb(LivingEntity target, ShieldInstance instance, DamageSource damageSource) {
            return damageSource.is(DamageTypeTags.IS_FIRE);
        }
    };
    static final Map<UUID, ShieldEndReason> BULWARK_END_REASON_BY_TARGET = new ConcurrentHashMap<>();
    static final Shield BULWARK = new Shield() {
        @Override
        public int getColorRgb() {
            return 0xE0C060;
        }

        @Override
        public int getPriority() {
            return 10;
        }

        @Override
        public void onEnded(LivingEntity target, ShieldInstance instance, ShieldEndReason reason) {
            BULWARK_END_REASON_BY_TARGET.put(target.getUUID(), reason);
        }
    };
    static final Shield THROWING = new Shield() {
        @Override
        public void onAbsorbed(LivingEntity target, ShieldInstance instance, DamageSource damageSource,
                               float absorbedAmount) {
            throw new IllegalStateException("dev shield throws on purpose");
        }
    };
    private static final float WARD_AMOUNT = 8;
    private static final float FIRE_WARD_AMOUNT = 6;
    private static final int DEV_SHIELD_DURATION_TICKS = 400;

    private DevShields() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(ShieldRegistry.SHIELD_REGISTRY_KEY, helper -> {
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "ward"), WARD);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "fire_ward"), FIRE_WARD);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "bulwark"), BULWARK);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "throwing"), THROWING);
        });
    }

    @SubscribeEvent
    public static void onUseShieldItemOnSelf(PlayerInteractEvent.RightClickItem event) {
        if (isDevShieldItem(event.getItemStack())) {
            applyDevShieldOnServer(event.getItemStack(), event.getEntity(), event.getEntity());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onUseShieldItemOnEntity(PlayerInteractEvent.EntityInteract event) {
        if (isDevShieldItem(event.getItemStack()) && event.getTarget() instanceof LivingEntity target) {
            applyDevShieldOnServer(event.getItemStack(), target, event.getEntity());
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    private static boolean isDevShieldItem(ItemStack usedItem) {
        return usedItem.is(Items.LAPIS_LAZULI) || usedItem.is(Items.MAGMA_CREAM);
    }

    private static void applyDevShieldOnServer(ItemStack usedItem, LivingEntity target, Player applier) {
        if (target.level().isClientSide) {
            return;
        }
        if (usedItem.is(Items.LAPIS_LAZULI)) {
            ShieldAPI.apply(target, WARD, applier, WARD_AMOUNT, DEV_SHIELD_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        } else {
            ShieldAPI.apply(target, FIRE_WARD, applier, FIRE_WARD_AMOUNT, DEV_SHIELD_DURATION_TICKS,
                    AbilityAPI.MIN_LEVEL);
        }
    }
}
