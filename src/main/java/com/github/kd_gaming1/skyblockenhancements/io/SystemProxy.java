package com.github.kd_gaming1.skyblockenhancements.io;

import com.github.kd_gaming1.skyblockenhancements.SkyblockEnhancements;
import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.WinReg;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Sends the downloads of this mod through the proxy that the player's browser uses, which Java ignores. VPNs and tools
 * against blocked sites often work that way.
 *
 * <p>Java can do it too, with {@code java.net.useSystemProxies}, but only for the whole game and all other mods.
 */
final class SystemProxy extends ProxySelector {

    private static final String WINDOWS_SETTINGS =
            "Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings";

    /** The proxies as Windows writes them, or null if there are none. */
    private final Supplier<String> setting;

    SystemProxy() {
        this(SystemProxy::readSetting);
    }

    SystemProxy(Supplier<String> setting) {
        this.setting = setting;
    }

    /** Asked for each download, so that a VPN can be started while the game runs. */
    @Override
    public List<Proxy> select(URI uri) {
        ProxySelector java = ProxySelector.getDefault();
        List<Proxy> chosen = java != null ? java.select(uri) : List.of(Proxy.NO_PROXY);
        // A proxy from the start arguments of the game was chosen for it, so it goes first.
        if (chosen.stream().anyMatch(proxy -> proxy.type() != Proxy.Type.DIRECT)) {
            return chosen;
        }
        return List.of(parse(setting.get(), uri.getScheme()));
    }

    @Override
    public void connectFailed(URI uri, SocketAddress address, IOException e) {
        SkyblockEnhancements.LOGGER.debug("Could not connect to the proxy {}", address, e);
    }

    /**
     * Reads {@code host:port}, or a list such as {@code http=host:port;https=host:port}. SOCKS proxies are left out, as
     * Java's HTTP client cannot use them.
     */
    static Proxy parse(String setting, String scheme) {
        if (setting == null) {
            return Proxy.NO_PROXY;
        }
        for (String entry : setting.split("[;\\s]+")) {
            int equals = entry.indexOf('=');
            if (equals >= 0 && !entry.substring(0, equals).equalsIgnoreCase(scheme)) {
                continue;
            }
            String address = entry.substring(equals + 1);
            if (address.isEmpty()) {
                continue;
            }
            try {
                URI proxy = URI.create(address.contains("://") ? address : "http://" + address);
                String type = proxy.getScheme().toLowerCase(Locale.ROOT);
                if (proxy.getHost() != null && proxy.getPort() > 0 && type.startsWith("http")) {
                    return new Proxy(
                            Proxy.Type.HTTP, InetSocketAddress.createUnresolved(proxy.getHost(), proxy.getPort()));
                }
            } catch (IllegalArgumentException e) {
                SkyblockEnhancements.LOGGER.debug("The system has a proxy that is not a link", e);
            }
        }
        return Proxy.NO_PROXY;
    }

    private static String readSetting() {
        if (!Platform.isWindows()) {
            String lowerCase = System.getenv("https_proxy");
            return lowerCase != null ? lowerCase : System.getenv("HTTPS_PROXY");
        }
        try {
            WinReg.HKEY user = WinReg.HKEY_CURRENT_USER;
            boolean on = Advapi32Util.registryValueExists(user, WINDOWS_SETTINGS, "ProxyEnable")
                    && Advapi32Util.registryGetIntValue(user, WINDOWS_SETTINGS, "ProxyEnable") != 0
                    && Advapi32Util.registryValueExists(user, WINDOWS_SETTINGS, "ProxyServer");
            return on ? Advapi32Util.registryGetStringValue(user, WINDOWS_SETTINGS, "ProxyServer") : null;
        } catch (RuntimeException | LinkageError e) {
            SkyblockEnhancements.LOGGER.debug("Could not read the proxy of the system", e);
            return null;
        }
    }
}
