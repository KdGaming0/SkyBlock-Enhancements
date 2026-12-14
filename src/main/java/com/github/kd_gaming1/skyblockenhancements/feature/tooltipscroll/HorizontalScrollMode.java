package com.github.kd_gaming1.skyblockenhancements.feature.tooltipscroll;

/** Controls how horizontal tooltip scrolling is triggered. */
public enum HorizontalScrollMode {
    /** Hold Left or Right Ctrl + wheel, or use native horizontal scroll (trackpad/tilt wheel). */
    CTRL,
    /** Hold Left or Right Shift + wheel, or use native horizontal scroll (trackpad/tilt wheel). */
    SHIFT,
    /** Only native horizontal scroll (trackpad/tilt wheel); mouse wheel always scrolls vertically. */
    NATIVE_ONLY,
    /** Disables horizontal tooltip scrolling completely. */
    OFF
}
