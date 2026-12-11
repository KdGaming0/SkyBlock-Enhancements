package com.github.kd_gaming1.skyblockenhancements.feature.fullbright;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Reflection-based Iris shader-pack detection used by Fullbright to switch automatically to the
 * gamma fallback path whenever a shader pack is active.
 */
public final class IrisCompat {

    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");

    private static final Object IRIS_API_INSTANCE;
    private static final Method IS_SHADER_PACK_IN_USE;

    private static boolean cachedShadersActive;

    static {
        Object instance = null;
        Method method = null;
        if (IRIS_LOADED) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                instance = api.getMethod("getInstance").invoke(null);
                // Resolve from the interface rather than the concrete implementation class.
                method = api.getMethod("isShaderPackInUse");
            } catch (Exception ignored) {
                instance = null;
                method = null;
            }
        }
        IRIS_API_INSTANCE = instance;
        IS_SHADER_PACK_IN_USE = method;
    }

    private IrisCompat() {}

    /** Refreshes the cached Iris shader state once per client tick. */
    public static void tick() {
        if (!IRIS_LOADED || IS_SHADER_PACK_IN_USE == null) {
            return;
        }
        try {
            cachedShadersActive = (boolean) IS_SHADER_PACK_IN_USE.invoke(IRIS_API_INSTANCE);
        } catch (Exception ignored) {
            cachedShadersActive = false;
        }
    }

    /** Returns {@code true} if Iris is loaded and a shader pack is currently active. */
    public static boolean isShadersActive() {
        return cachedShadersActive;
    }
}
