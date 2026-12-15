package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.silvertide.player_abilities.PlayerAbilities;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.mark.Mark;
import net.silvertide.player_abilities.api.mark.MarkAPI;
import net.silvertide.player_abilities.api.mark.MarkRegistry;

@EventBusSubscriber(modid = PlayerAbilities.MOD_ID)
public final class DevMarks {
    static final Mark HUNTERS_MARK = new HuntersMark();
    static final Mark MARKED_FOR_DEATH = new MarkedForDeathMark();
    static final Mark EXPOSED = new ExposedMark();
    static final Mark THROWING = new ThrowingMark();
    private static final int HUNTERS_MARK_DURATION_TICKS = 600;
    private static final int MARKED_FOR_DEATH_DURATION_TICKS = 120;
    private static final int EXPOSED_DURATION_TICKS = 100;

    private DevMarks() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        event.register(MarkRegistry.MARK_REGISTRY_KEY, helper -> {
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "hunters_mark"), HUNTERS_MARK);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "marked_for_death"), MARKED_FOR_DEATH);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "exposed"), EXPOSED);
            helper.register(ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, "throwing"), THROWING);
        });
    }

    @SubscribeEvent
    public static void onAttackWithMarkingItem(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer attacker) || !(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        ItemStack heldItem = attacker.getMainHandItem();
        if (heldItem.is(Items.STICK)) {
            MarkAPI.apply(target, HUNTERS_MARK, attacker, HUNTERS_MARK_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        } else if (heldItem.is(Items.BONE)) {
            MarkAPI.apply(target, MARKED_FOR_DEATH, attacker, MARKED_FOR_DEATH_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        } else if (heldItem.is(Items.BLAZE_ROD)) {
            MarkAPI.applyStacks(target, EXPOSED, attacker, EXPOSED_DURATION_TICKS, AbilityAPI.MIN_LEVEL, 1);
        } else if (heldItem.is(Items.BLAZE_POWDER)) {
            MarkAPI.apply(target, EXPOSED, attacker, EXPOSED_DURATION_TICKS, AbilityAPI.MIN_LEVEL);
        }
    }
}
