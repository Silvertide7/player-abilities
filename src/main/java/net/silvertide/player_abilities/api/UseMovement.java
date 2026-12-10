package net.silvertide.player_abilities.api;

public record UseMovement(double speedMultiplier, boolean jumpDisabled) {
    public static final UseMovement NORMAL = new UseMovement(1.0, false);
    public static final UseMovement FROZEN = new UseMovement(0.0, true);

    public UseMovement {
        if (!(speedMultiplier >= 0.0 && speedMultiplier <= 1.0)) {
            throw new IllegalArgumentException("Use movement speed multiplier must be between 0 and 1, got " + speedMultiplier);
        }
    }

    public static UseMovement slowed(double speedMultiplier) {
        return new UseMovement(speedMultiplier, false);
    }
}
