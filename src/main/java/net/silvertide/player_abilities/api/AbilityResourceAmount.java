package net.silvertide.player_abilities.api;

public record AbilityResourceAmount(int flatValue, float maxValueFraction) {
    public static final AbilityResourceAmount NONE = flat(0);
    public static final AbilityResourceAmount TENTH = new AbilityResourceAmount(0, 0.1f);
    public static final AbilityResourceAmount QUARTER = new AbilityResourceAmount(0, 0.25f);
    public static final AbilityResourceAmount HALF = new AbilityResourceAmount(0, 0.5f);
    public static final AbilityResourceAmount THREE_QUARTERS = new AbilityResourceAmount(0, 0.75f);
    public static final AbilityResourceAmount FULL = new AbilityResourceAmount(0, 1.0f);

    public AbilityResourceAmount {
        if (flatValue < 0 || maxValueFraction < 0 || maxValueFraction > 1) {
            throw new IllegalArgumentException("Ability resource amount needs a non-negative flatValue and a maxValueFraction between 0 and 1");
        }
        if (flatValue > 0 && maxValueFraction > 0) {
            throw new IllegalArgumentException("Ability resource amount is either a flatValue or a maxValueFraction, not both");
        }
    }

    public static AbilityResourceAmount flat(int value) {
        return new AbilityResourceAmount(value, 0);
    }

    public boolean isNone() {
        return flatValue == 0 && maxValueFraction == 0;
    }

    public int resolve(int maxValue) {
        return maxValueFraction > 0 ? (int) Math.max(1, Math.round((double) maxValue * maxValueFraction))
                : Math.min(flatValue, maxValue);
    }
}
