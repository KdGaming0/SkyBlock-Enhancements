package com.github.kd_gaming1.skyblockenhancements.feature.fullbright;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Reflection-based Iris shader-pack detection used by Fullbright to switch automatically to the
 * gamma fallback path whenever a shader pack is active.
 */
public final class IrisCompat {

    private static final boolean IRIS_LOADED = FabricLoader.getInstance().isModLoaded("iris");

    private static final MethodHandle IS_SHADER_PACK_IN_USE;

    private static boolean cachedShadersActive;

    static {
        MethodHandle boundHandle = null;
        if (IRIS_LOADED) {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object instance = api.getMethod("getInstance").invoke(null);
                // Resolve from the interface rather than the concrete implementation class.
                MethodHandle unreflect =
                        MethodHandles.publicLookup()
                                .findVirtual(
                                        api,
                                        "isShaderPackInUse",
                                        MethodType.methodType(boolean.class));
                boundHandle = unreflect.bindTo(instance);
            } catch (Throwable ignored) {
                boundHandle = null;
            }
        }
        IS_SHADER_PACK_IN_USE = boundHandle;
    }

    private IrisCompat() {}

    /** Refreshes the cached Iris shader state once per client tick. */
    public static void tick() {
        if (!IRIS_LOADED || IS_SHADER_PACK_IN_USE == null) {
            return;
        }
        try {
            cachedShadersActive = (boolean) IS_SHADER_PACK_IN_USE.invokeExact();
        } catch (Throwable ignored) {
            cachedShadersActive = false;
        }
    }

    /** Returns {@code true} if Iris is loaded and a shader pack is currently active. */
    public static boolean isShadersActive() {
        return cachedShadersActive;
    }
}
