package net.silvertide.player_abilities;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.config.AbilityConfig.ResourceCostConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceCostConfigTest {
    private static final String FLAT_AND_NAMED_AMOUNTS = "{\"required\":\"quarter\",\"consumed\":[10,\"half\",\"full\"]}";

    @Test
    void parsesFlatAndNamedAmountsPerLevel() {
        ResourceCostConfig config = parse(FLAT_AND_NAMED_AMOUNTS);
        assertEquals(AbilityResourceAmount.QUARTER, config.required().orElseThrow().resolve(1));
        assertEquals(AbilityResourceAmount.flat(10), config.consumed().orElseThrow().resolve(1));
        assertEquals(AbilityResourceAmount.HALF, config.consumed().orElseThrow().resolve(2));
        assertEquals(AbilityResourceAmount.FULL, config.consumed().orElseThrow().resolve(3));
    }

    @Test
    void encodesBackToTheSameJson() {
        JsonElement encoded = ResourceCostConfig.CODEC.encodeStart(JsonOps.INSTANCE, parse(FLAT_AND_NAMED_AMOUNTS))
                .getOrThrow();
        assertEquals(JsonParser.parseString(FLAT_AND_NAMED_AMOUNTS), encoded);
    }

    @Test
    void survivesTheNbtRoundTripUsedToSyncConfigsToClients() {
        ResourceCostConfig config = parse(FLAT_AND_NAMED_AMOUNTS);
        Tag encoded = ResourceCostConfig.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow();
        assertEquals(config, ResourceCostConfig.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    void rejectsUnknownNamesAndNegativeValues() {
        assertTrue(ResourceCostConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"required\":\"third\"}"))
                .isError());
        assertTrue(ResourceCostConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"consumed\":-5}"))
                .isError());
    }

    private static ResourceCostConfig parse(String json) {
        return ResourceCostConfig.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }
}
