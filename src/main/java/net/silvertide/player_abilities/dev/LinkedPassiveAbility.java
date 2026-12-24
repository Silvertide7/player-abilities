package net.silvertide.player_abilities.dev;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.silvertide.player_abilities.api.AbilityAPI;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AttributeGrant;
import net.silvertide.player_abilities.api.PassiveAbility;

import java.util.List;

public final class LinkedPassiveAbility extends PassiveAbility {
    private static final double ARMOR_BONUS = 2.0;

    private final ResourceLocation partnerId;
    private final boolean revokesPartner;

    LinkedPassiveAbility(String partnerPath, boolean revokesPartner) {
        this.partnerId = ResourceLocation.fromNamespaceAndPath(DevAbilities.DEV_NAMESPACE, partnerPath);
        this.revokesPartner = revokesPartner;
    }

    @Override
    public boolean isDisabledInAdventureMode() {
        return true;
    }

    @Override
    public List<AttributeGrant> getAttributeGrants(int level) {
        return List.of(new AttributeGrant(Attributes.ARMOR, ARMOR_BONUS, AttributeModifier.Operation.ADD_VALUE));
    }

    @Override
    public void onDeactivated(ServerPlayer player, int level) {
        AbilityRegistry.getPassive(partnerId).ifPresent(partner -> {
            if (revokesPartner) {
                AbilityAPI.getGrantsBySource(player).keySet().forEach(source -> AbilityAPI.revoke(player, source, partner));
            } else {
                AbilityAPI.setPassiveEnabled(player, partner, false);
            }
        });
    }
}
