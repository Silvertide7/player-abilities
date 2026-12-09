package net.silvertide.player_abilities.api;

import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;

public record ResourceAttributeGrant(Holder<Attribute> attribute, AttributeModifier.Operation operation,
                                     AbilityResourceAmount threshold, double amountAtThreshold, double amountAtMax,
                                     Optional<Ability> resourceHolder) {
    public ResourceAttributeGrant {
        Objects.requireNonNull(attribute, "attribute");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(threshold, "threshold");
        Objects.requireNonNull(resourceHolder, "resourceHolder");
        if (!Double.isFinite(amountAtThreshold) || !Double.isFinite(amountAtMax)) {
            throw new IllegalArgumentException("Resource attribute grant amounts must be finite numbers");
        }
    }

    public ResourceAttributeGrant(Holder<Attribute> attribute, AttributeModifier.Operation operation,
                                  AbilityResourceAmount threshold, double amountAtThreshold, double amountAtMax) {
        this(attribute, operation, threshold, amountAtThreshold, amountAtMax, Optional.empty());
    }

    public static ResourceAttributeGrant atThreshold(Holder<Attribute> attribute, AttributeModifier.Operation operation,
                                                     AbilityResourceAmount threshold, double amount) {
        return new ResourceAttributeGrant(attribute, operation, threshold, amount, amount);
    }

    public static ResourceAttributeGrant atThreshold(Holder<Attribute> attribute, AttributeModifier.Operation operation,
                                                     AbilityResourceAmount threshold, double amount, Ability resourceHolder) {
        return new ResourceAttributeGrant(attribute, operation, threshold, amount, amount, Optional.of(resourceHolder));
    }

    public Ability readsResourceOf(Ability declaringAbility) {
        return resourceHolder.orElse(declaringAbility);
    }

    public OptionalDouble resolveAmount(int value, int maxValue) {
        int thresholdValue = Math.max(1, threshold.maxValueFraction() > 0 ? threshold.resolve(maxValue) : threshold.flatValue());
        if (value < thresholdValue) {
            return OptionalDouble.empty();
        }
        if (value >= maxValue) {
            return OptionalDouble.of(amountAtMax);
        }
        double progressFromThresholdToMax = (double) (value - thresholdValue) / (maxValue - thresholdValue);
        return OptionalDouble.of(amountAtThreshold + (amountAtMax - amountAtThreshold) * progressFromThresholdToMax);
    }
}
