package net.silvertide.player_abilities.data;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.silvertide.player_abilities.PlayerAbilities;

import java.util.function.Supplier;

public final class AbilityAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, PlayerAbilities.MOD_ID);

    public static final Supplier<AttachmentType<AbilityData>> ABILITY_DATA = ATTACHMENT_TYPES.register(
            "ability_data",
            () -> AttachmentType.builder(AbilityData::new).serialize(AbilityData.CODEC).copyOnDeath().build());

    public static final Supplier<AttachmentType<MarkData>> MARK_DATA = ATTACHMENT_TYPES.register(
            "mark_data",
            () -> AttachmentType.builder(MarkData::new).build());

    public static final Supplier<AttachmentType<AuraData>> AURA_DATA = ATTACHMENT_TYPES.register(
            "aura_data",
            () -> AttachmentType.builder(AuraData::new).build());

    public static final Supplier<AttachmentType<ShieldData>> SHIELD_DATA = ATTACHMENT_TYPES.register(
            "shield_data",
            () -> AttachmentType.builder(ShieldData::new).build());

    public static final Supplier<AttachmentType<SelectionData>> SELECTION_DATA = ATTACHMENT_TYPES.register(
            "selection_data",
            () -> AttachmentType.builder(SelectionData::new).build());

    private AbilityAttachments() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
