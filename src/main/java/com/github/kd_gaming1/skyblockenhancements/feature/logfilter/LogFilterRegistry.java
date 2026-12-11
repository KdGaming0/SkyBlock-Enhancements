package com.github.kd_gaming1.skyblockenhancements.feature.logfilter;

import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.Logger;

/**
 * Installs custom Log4j filters on the root logger once during client initialization.
 */
public final class LogFilterRegistry {

    private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

    private LogFilterRegistry() {}

    /** Attaches all SBE log filters to the root logger. Safe to call multiple times. */
    public static void register() {
        if (!REGISTERED.compareAndSet(false, true)) {
            return;
        }
        if (LogManager.getRootLogger() instanceof Logger rootLogger) {
            rootLogger.addFilter(new TextureSignatureFilter());
        }
    }
}
