package com.github.kd_gaming1.skyblockenhancements.feature.confirmdisconnect;

/** How multiplayer disconnects from the pause menu are confirmed. */
public enum ConfirmDisconnectMode {
    OFF,
    CONFIRM_SCREEN,
    DOUBLE_CLICK,
    TRIPLE_CLICK;

    /** Returns the number of clicks required for click-based confirmation modes, or 1 otherwise. */
    public int requiredClicks() {
        return switch (this) {
            case DOUBLE_CLICK -> 2;
            case TRIPLE_CLICK -> 3;
            default -> 1;
        };
    }
}
