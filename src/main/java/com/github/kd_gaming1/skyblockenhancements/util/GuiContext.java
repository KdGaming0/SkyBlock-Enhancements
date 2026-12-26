package com.github.kd_gaming1.skyblockenhancements.util;

import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/**
 * Low-overhead cached title lookup for {@link AbstractContainerScreen} instances.
 *
 * <p>Stripped container titles are cached per screen instance in a {@link WeakHashMap}, so closed
 * screens are garbage-collected automatically with no explicit cleanup. Non-container screens
 * short-circuit without touching the cache.
 */
public final class GuiContext {

    private static final WeakHashMap<Screen, String> TITLE_CACHE = new WeakHashMap<>();
    private static final WeakReference<Screen> EMPTY_REF = new WeakReference<>(null);
    private static WeakReference<Screen> lastScreenRef = EMPTY_REF;
    private static String lastTitle;

    private GuiContext() {}

    /**
     * Returns the cached color-stripped title for a container screen, or {@code null} when
     * {@code screen} is not an {@link AbstractContainerScreen} or has an empty title.
     */
    public static @Nullable String getTitleOrNull(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) {
            return null;
        }
        if (lastScreenRef.get() == container) {
            return lastTitle.isEmpty() ? null : lastTitle;
        }
        String title = TITLE_CACHE.get(container);
        if (title == null) {
            title = extractTitle(container);
            TITLE_CACHE.put(container, title);
        }
        lastScreenRef = new WeakReference<>(container);
        lastTitle = title;
        return title.isEmpty() ? null : title;
    }

    /**
     * Returns the cached color-stripped title for a container screen, or {@link Optional#empty()}
     * when {@code screen} is not an {@link AbstractContainerScreen} or has an empty title.
     */
    public static Optional<String> getTitle(Screen screen) {
        String title = getTitleOrNull(screen);
        return title == null ? Optional.empty() : Optional.of(title);
    }

    /**
     * Returns {@code true} if {@code screen} is a container screen whose title starts with
     * {@code prefix}.
     */
    public static boolean matches(Screen screen, String prefix) {
        if (prefix == null) {
            return false;
        }
        String title = getTitleOrNull(screen);
        return title != null && title.startsWith(prefix);
    }

    /**
     * Returns {@code true} if {@code screen} is a container screen whose title contains
     * {@code substring}.
     */
    public static boolean contains(Screen screen, String substring) {
        if (substring == null) {
            return false;
        }
        String title = getTitleOrNull(screen);
        return title != null && title.contains(substring);
    }

    /** Removes a screen from the title cache (useful if a screen's title mutates). */
    public static void invalidate(Screen screen) {
        if (screen != null) {
            if (lastScreenRef.get() == screen) {
                lastScreenRef = EMPTY_REF;
                lastTitle = null;
            }
            TITLE_CACHE.remove(screen);
        }
    }

    /** Clears all cached screen titles to release references immediately. */
    public static void clear() {
        lastScreenRef = EMPTY_REF;
        lastTitle = null;
        TITLE_CACHE.clear();
    }

    private static String extractTitle(AbstractContainerScreen<?> container) {
        Component title = container.getTitle();
        return title == null ? "" : TextUtil.stripColorCodes(title.getString());
    }
}
