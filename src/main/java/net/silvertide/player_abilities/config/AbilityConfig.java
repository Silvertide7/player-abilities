package net.silvertide.player_abilities.config;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.silvertide.player_abilities.api.Ability;
import net.silvertide.player_abilities.api.AbilityRegistry;
import net.silvertide.player_abilities.api.AbilityResource;
import net.silvertide.player_abilities.api.AbilityResourceAmount;
import net.silvertide.player_abilities.api.AbilityResourceCost;
import net.silvertide.player_abilities.api.AbilityResourcePersistence;
import net.silvertide.player_abilities.api.AttributeGrant;
import net.silvertide.player_abilities.api.EffectGrant;
import net.silvertide.player_abilities.api.ResourceAttributeGrant;
import net.silvertide.player_abilities.api.UseMovement;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public record AbilityConfig(Optional<Boolean> enabled,
                            CooldownConfig cooldown,
                            Optional<LeveledValue<Integer>> killRequirement,
                            Optional<LeveledValue<Float>> damageTakenRequirement,
                            UseConfig use,
                            Optional<LeveledValue<Integer>> effectDurationTicks,
                            Optional<Integer> maxLevel,
                            CategoryAndSwitchingConfig categoryAndSwitching,
                            Optional<PmmoUseRequirement> pmmoUseRequirement,
                            Optional<List<PmmoGrant>> pmmoGrants,
                            Optional<List<PuffishGrant>> puffishGrants,
                            Optional<List<AttributeGrantConfig>> attributeGrants,
                            Optional<List<EffectGrantConfig>> effectGrants,
                            Optional<ResourceConfig> resource,
                            CostConfig costs,
                            Optional<List<ResourceAttributeGrantConfig>> resourceAttributeGrants) {

    public record CooldownConfig(Optional<LeveledValue<Integer>> cooldownTicks,
                                 Optional<LeveledValue<Integer>> maxCharges) {
        public static final MapCodec<CooldownConfig> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                LeveledValue.codec(Codec.INT).optionalFieldOf("cooldown_ticks").forGetter(CooldownConfig::cooldownTicks),
                LeveledValue.codec(Codec.intRange(1, Integer.MAX_VALUE)).optionalFieldOf("max_charges")
                        .forGetter(CooldownConfig::maxCharges)
        ).apply(instance, CooldownConfig::new));
    }

    public record UseConfig(Optional<LeveledValue<Integer>> useTicks,
                            Optional<LeveledValue<UseMovement>> useMovement,
                            Optional<LeveledValue<Double>> useDriftBlocks,
                            Optional<LeveledValue<ResourceLocation>> useAnimation,
                            Optional<Boolean> canBeCountered) {
        private static final Map<String, UseMovement> USE_MOVEMENTS_BY_NAME = Map.of(
                "normal", UseMovement.NORMAL,
                "frozen", UseMovement.FROZEN);

        private static final Codec<UseMovement> NAMED_USE_MOVEMENT_CODEC = Codec.STRING.flatXmap(
                name -> Optional.ofNullable(USE_MOVEMENTS_BY_NAME.get(name)).map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unknown use movement '" + name
                                + "'; expected a speed multiplier from 0 to 1 or one of " + USE_MOVEMENTS_BY_NAME.keySet())),
                movement -> USE_MOVEMENTS_BY_NAME.entrySet().stream()
                        .filter(entry -> entry.getValue().equals(movement)).map(Map.Entry::getKey).findFirst()
                        .map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Use movement " + movement + " has no config name")));

        private static final Codec<UseMovement> USE_MOVEMENT_CODEC =
                Codec.either(Codec.doubleRange(0.0, 1.0), NAMED_USE_MOVEMENT_CODEC).xmap(
                        either -> either.map(UseMovement::slowed, Function.identity()),
                        movement -> USE_MOVEMENTS_BY_NAME.containsValue(movement)
                                ? Either.right(movement) : Either.left(movement.speedMultiplier()));

        public static final MapCodec<UseConfig> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                LeveledValue.codec(Codec.INT).optionalFieldOf("use_ticks").forGetter(UseConfig::useTicks),
                LeveledValue.codec(USE_MOVEMENT_CODEC).optionalFieldOf("use_movement").forGetter(UseConfig::useMovement),
                LeveledValue.codec(Codec.doubleRange(0.0, Double.MAX_VALUE)).optionalFieldOf("use_drift_blocks")
                        .forGetter(UseConfig::useDriftBlocks),
                LeveledValue.codec(ResourceLocation.CODEC).optionalFieldOf("use_animation").forGetter(UseConfig::useAnimation),
                Codec.BOOL.optionalFieldOf("can_be_countered").forGetter(UseConfig::canBeCountered)
        ).apply(instance, UseConfig::new));
    }

    public record CategoryAndSwitchingConfig(Optional<ResourceLocation> category, Optional<ResourceLocation> exclusiveGroup,
                                             Optional<Boolean> playerToggleable,
                                             Optional<Boolean> disabledInAdventureMode,
                                             Optional<Boolean> disabledInProtectedStructures) {
        public static final MapCodec<CategoryAndSwitchingConfig> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.optionalFieldOf("category").forGetter(CategoryAndSwitchingConfig::category),
                ResourceLocation.CODEC.optionalFieldOf("exclusive_group").forGetter(CategoryAndSwitchingConfig::exclusiveGroup),
                Codec.BOOL.optionalFieldOf("player_toggleable").forGetter(CategoryAndSwitchingConfig::playerToggleable),
                Codec.BOOL.optionalFieldOf("disabled_in_adventure_mode").forGetter(CategoryAndSwitchingConfig::disabledInAdventureMode),
                Codec.BOOL.optionalFieldOf("disabled_in_protected_structures")
                        .forGetter(CategoryAndSwitchingConfig::disabledInProtectedStructures)
        ).apply(instance, CategoryAndSwitchingConfig::new));
    }

    public record PmmoUseRequirement(String skill, LeveledValue<Integer> level) {
        public static final Codec<PmmoUseRequirement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("skill").forGetter(PmmoUseRequirement::skill),
                LeveledValue.codec(Codec.INT).fieldOf("level").forGetter(PmmoUseRequirement::level)
        ).apply(instance, PmmoUseRequirement::new));
    }

    public record PmmoGrant(String skill, int pmmoLevel, int abilityLevel) {
        public static final Codec<PmmoGrant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("skill").forGetter(PmmoGrant::skill),
                Codec.INT.fieldOf("level").forGetter(PmmoGrant::pmmoLevel),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ability_level", 1).forGetter(PmmoGrant::abilityLevel)
        ).apply(instance, PmmoGrant::new));
    }

    public record PuffishGrant(ResourceLocation category, String skill, int abilityLevel) {
        public static final Codec<PuffishGrant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("category").forGetter(PuffishGrant::category),
                Codec.STRING.fieldOf("skill").forGetter(PuffishGrant::skill),
                Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("ability_level", 1).forGetter(PuffishGrant::abilityLevel)
        ).apply(instance, PuffishGrant::new));
    }

    public record AttributeGrantConfig(Holder<Attribute> attribute, LeveledValue<Double> amount,
                                       AttributeModifier.Operation operation) {
        public static final Codec<AttributeGrantConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(AttributeGrantConfig::attribute),
                LeveledValue.codec(Codec.DOUBLE).fieldOf("amount").forGetter(AttributeGrantConfig::amount),
                AttributeModifier.Operation.CODEC.fieldOf("operation").forGetter(AttributeGrantConfig::operation)
        ).apply(instance, AttributeGrantConfig::new));

        public AttributeGrant resolve(int level) {
            return new AttributeGrant(attribute, amount.resolve(level), operation);
        }
    }

    public record EffectGrantConfig(Holder<MobEffect> effect, LeveledValue<Integer> durationTicks,
                                    LeveledValue<Integer> amplifier, boolean showParticles, boolean showIcon) {
        private static final LeveledValue<Integer> NO_AMPLIFIER = new LeveledValue<>(List.of(0));

        public static final Codec<EffectGrantConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.MOB_EFFECT.holderByNameCodec().fieldOf("effect").forGetter(EffectGrantConfig::effect),
                LeveledValue.codec(Codec.INT).fieldOf("duration_ticks").forGetter(EffectGrantConfig::durationTicks),
                LeveledValue.codec(Codec.INT).optionalFieldOf("amplifier", NO_AMPLIFIER).forGetter(EffectGrantConfig::amplifier),
                Codec.BOOL.optionalFieldOf("show_particles", true).forGetter(EffectGrantConfig::showParticles),
                Codec.BOOL.optionalFieldOf("show_icon", true).forGetter(EffectGrantConfig::showIcon)
        ).apply(instance, EffectGrantConfig::new));

        public EffectGrant resolve(int level) {
            return new EffectGrant(effect, durationTicks.resolve(level), amplifier.resolve(level), showParticles, showIcon);
        }
    }

    public record ResourceConfig(Optional<LeveledValue<Integer>> maxValue, Optional<LeveledValue<Integer>> holdTicks,
                                 Optional<LeveledValue<Integer>> decayIntervalTicks,
                                 Optional<AbilityResourcePersistence> persistence) {
        public static final Codec<ResourceConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LeveledValue.codec(ExtraCodecs.POSITIVE_INT).optionalFieldOf("max_value")
                        .forGetter(ResourceConfig::maxValue),
                LeveledValue.codec(ExtraCodecs.NON_NEGATIVE_INT).optionalFieldOf("hold_ticks")
                        .forGetter(ResourceConfig::holdTicks),
                LeveledValue.codec(ExtraCodecs.NON_NEGATIVE_INT).optionalFieldOf("decay_interval_ticks")
                        .forGetter(ResourceConfig::decayIntervalTicks),
                AbilityResourcePersistence.CODEC.optionalFieldOf("persistence")
                        .forGetter(ResourceConfig::persistence)
        ).apply(instance, ResourceConfig::new));

        public AbilityResource applyTo(AbilityResource declared, int level) {
            return new AbilityResource(
                    maxValue.map(leveled -> leveled.resolve(level)).orElse(declared.maxValue()),
                    holdTicks.map(leveled -> leveled.resolve(level)).orElse(declared.holdTicks()),
                    decayIntervalTicks.map(leveled -> leveled.resolve(level)).orElse(declared.decayIntervalTicks()),
                    declared.colors(),
                    persistence.orElse(declared.persistence()));
        }
    }

    public record ResourceCostConfig(Optional<LeveledValue<AbilityResourceAmount>> required,
                                     Optional<LeveledValue<AbilityResourceAmount>> consumed) {
        private static final Map<String, AbilityResourceAmount> MAX_VALUE_FRACTIONS_BY_NAME = Map.of(
                "tenth", AbilityResourceAmount.TENTH,
                "quarter", AbilityResourceAmount.QUARTER,
                "half", AbilityResourceAmount.HALF,
                "three_quarters", AbilityResourceAmount.THREE_QUARTERS,
                "full", AbilityResourceAmount.FULL);

        private static final Codec<AbilityResourceAmount> NAMED_FRACTION_CODEC = Codec.STRING.flatXmap(
                name -> Optional.ofNullable(MAX_VALUE_FRACTIONS_BY_NAME.get(name)).map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Unknown resource amount '" + name
                                + "'; expected a whole number or one of " + MAX_VALUE_FRACTIONS_BY_NAME.keySet())),
                amount -> MAX_VALUE_FRACTIONS_BY_NAME.entrySet().stream()
                        .filter(entry -> entry.getValue().equals(amount)).map(Map.Entry::getKey).findFirst()
                        .map(DataResult::success)
                        .orElseGet(() -> DataResult.error(() -> "Resource amount " + amount + " has no config name")));

        private static final Codec<AbilityResourceAmount> AMOUNT_CODEC =
                Codec.either(ExtraCodecs.NON_NEGATIVE_INT, NAMED_FRACTION_CODEC).xmap(
                        either -> either.map(AbilityResourceAmount::flat, Function.identity()),
                        amount -> amount.maxValueFraction() > 0 ? Either.right(amount) : Either.left(amount.flatValue()));

        public static final Codec<ResourceCostConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                LeveledValue.codec(AMOUNT_CODEC).optionalFieldOf("required").forGetter(ResourceCostConfig::required),
                LeveledValue.codec(AMOUNT_CODEC).optionalFieldOf("consumed").forGetter(ResourceCostConfig::consumed)
        ).apply(instance, ResourceCostConfig::new));

        public AbilityResourceCost applyTo(AbilityResourceCost declared, int level) {
            return new AbilityResourceCost(declared.holder(),
                    required.map(leveled -> leveled.resolve(level)).orElse(declared.required()),
                    consumed.map(leveled -> leveled.resolve(level)).orElse(declared.consumed()));
        }
    }

    public record CostConfig(Optional<ResourceCostConfig> resourceCost, Optional<LeveledValue<Integer>> manaCost) {
        public static final MapCodec<CostConfig> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceCostConfig.CODEC.optionalFieldOf("resource_cost").forGetter(CostConfig::resourceCost),
                LeveledValue.codec(ExtraCodecs.NON_NEGATIVE_INT).optionalFieldOf("mana_cost").forGetter(CostConfig::manaCost)
        ).apply(instance, CostConfig::new));
    }

    public record ResourceAttributeGrantConfig(Holder<Attribute> attribute, AttributeModifier.Operation operation,
                                               LeveledValue<AbilityResourceAmount> threshold,
                                               LeveledValue<Double> amount,
                                               Optional<LeveledValue<Double>> amountAtMax,
                                               Optional<ResourceLocation> resource) {
        private static final Codec<Double> FINITE_DOUBLE = Codec.DOUBLE.validate(amount -> Double.isFinite(amount)
                ? DataResult.success(amount)
                : DataResult.error(() -> "Resource attribute grant amount must be a finite number, got " + amount));

        public static final Codec<ResourceAttributeGrantConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(ResourceAttributeGrantConfig::attribute),
                AttributeModifier.Operation.CODEC.fieldOf("operation").forGetter(ResourceAttributeGrantConfig::operation),
                LeveledValue.codec(ResourceCostConfig.AMOUNT_CODEC).fieldOf("threshold").forGetter(ResourceAttributeGrantConfig::threshold),
                LeveledValue.codec(FINITE_DOUBLE).fieldOf("amount").forGetter(ResourceAttributeGrantConfig::amount),
                LeveledValue.codec(FINITE_DOUBLE).optionalFieldOf("amount_at_max").forGetter(ResourceAttributeGrantConfig::amountAtMax),
                ResourceLocation.CODEC.optionalFieldOf("resource").forGetter(ResourceAttributeGrantConfig::resource)
        ).apply(instance, ResourceAttributeGrantConfig::new));

        public Optional<ResourceAttributeGrant> resolve(int level) {
            Optional<Ability> resourceHolder = resource.map(AbilityRegistry.ABILITIES::get);
            if (resource.isPresent() && resourceHolder.isEmpty()) {
                return Optional.empty();
            }
            double amountAtThreshold = amount.resolve(level);
            return Optional.of(new ResourceAttributeGrant(attribute, operation, threshold.resolve(level), amountAtThreshold,
                    amountAtMax.map(leveled -> leveled.resolve(level)).orElse(amountAtThreshold), resourceHolder));
        }
    }

    public static final Codec<AbilityConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("enabled").forGetter(AbilityConfig::enabled),
            CooldownConfig.MAP_CODEC.forGetter(AbilityConfig::cooldown),
            LeveledValue.codec(Codec.INT).optionalFieldOf("kill_requirement").forGetter(AbilityConfig::killRequirement),
            LeveledValue.codec(Codec.FLOAT).optionalFieldOf("damage_taken_requirement").forGetter(AbilityConfig::damageTakenRequirement),
            UseConfig.MAP_CODEC.forGetter(AbilityConfig::use),
            LeveledValue.codec(Codec.INT).optionalFieldOf("effect_duration_ticks").forGetter(AbilityConfig::effectDurationTicks),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("max_level").forGetter(AbilityConfig::maxLevel),
            CategoryAndSwitchingConfig.MAP_CODEC.forGetter(AbilityConfig::categoryAndSwitching),
            PmmoUseRequirement.CODEC.optionalFieldOf("pmmo_use_requirement").forGetter(AbilityConfig::pmmoUseRequirement),
            PmmoGrant.CODEC.listOf().optionalFieldOf("pmmo_grants").forGetter(AbilityConfig::pmmoGrants),
            PuffishGrant.CODEC.listOf().optionalFieldOf("puffish_grants").forGetter(AbilityConfig::puffishGrants),
            AttributeGrantConfig.CODEC.listOf().optionalFieldOf("attribute_grants").forGetter(AbilityConfig::attributeGrants),
            EffectGrantConfig.CODEC.listOf().optionalFieldOf("effect_grants").forGetter(AbilityConfig::effectGrants),
            ResourceConfig.CODEC.optionalFieldOf("resource").forGetter(AbilityConfig::resource),
            CostConfig.MAP_CODEC.forGetter(AbilityConfig::costs),
            ResourceAttributeGrantConfig.CODEC.listOf().optionalFieldOf("resource_attribute_grants").forGetter(AbilityConfig::resourceAttributeGrants)
    ).apply(instance, AbilityConfig::new));
}
