package com.github.kd_gaming1.skyblockenhancements.io;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class SystemProxyTest {

    private static final URI LINK = URI.create("https://example.com/list");

    @Test
    void readsTheFormsThatSystemsUse() {
        for (String setting : List.of(
                "127.0.0.1:8080",
                "http://127.0.0.1:8080",
                "http://127.0.0.1:8080/",
                "http=10.0.0.1:1;https=127.0.0.1:8080;socks=10.0.0.1:2")) {
            assertEquals(http("127.0.0.1", 8080), SystemProxy.parse(setting, "https"), setting);
        }
    }

    @Test
    void connectsDirectlyWithoutAProxyItCanUse() {
        assertEquals(Proxy.NO_PROXY, SystemProxy.parse(null, "https"));
        for (String setting : List.of(
                "", ";", "https=", "host", "host:x", "not a proxy", "socks=127.0.0.1:1080", "socks5://127.0.0.1:1080")) {
            assertEquals(Proxy.NO_PROXY, SystemProxy.parse(setting, "https"), setting);
        }
    }

    @Test
    void aProxyCanBeSwitchedOnWhileTheGameRuns() {
        AtomicReference<String> setting = new AtomicReference<>();
        SystemProxy proxies = new SystemProxy(setting::get);
        assertEquals(List.of(Proxy.NO_PROXY), proxies.select(LINK));
        setting.set("127.0.0.1:8080");
        assertEquals(List.of(http("127.0.0.1", 8080)), proxies.select(LINK));
    }

    private static Proxy http(String host, int port) {
        return new Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(host, port));
    }
}
