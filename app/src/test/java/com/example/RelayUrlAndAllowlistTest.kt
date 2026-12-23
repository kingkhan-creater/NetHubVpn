package com.example

import com.example.service.RelayWebSocketClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelayUrlAndAllowlistTest {

    @Test
    fun normalizeRelayUrl_upgradesHttpAndAppendsNodePath() {
        assertEquals(
            "wss://relay.example.com/ws/node",
            RelayWebSocketClient.normalizeRelayUrl("https://relay.example.com")
        )
        assertEquals(
            "ws://192.168.1.50:4000/ws/node",
            RelayWebSocketClient.normalizeRelayUrl("http://192.168.1.50:4000/")
        )
        assertEquals(
            "wss://my-tunnel.trycloudflare.com/ws/node",
            RelayWebSocketClient.normalizeRelayUrl("wss://my-tunnel.trycloudflare.com/ws/node")
        )
        assertNull(RelayWebSocketClient.normalizeRelayUrl(""))
        assertNull(RelayWebSocketClient.normalizeRelayUrl("ftp://relay.example.com"))
    }

    @Test
    fun isTargetAllowed_permitsAllowlistedHttpsGetAndHead() {
        assertTrue(RelayWebSocketClient.isTargetAllowed("https://httpbin.org/ip", "GET").first)
        assertTrue(RelayWebSocketClient.isTargetAllowed("https://example.com/", "HEAD").first)
        assertTrue(RelayWebSocketClient.isTargetAllowed("https://jsonplaceholder.typicode.com/todos/1", "GET").first)
    }

    @Test
    fun isTargetAllowed_blocksHttpSsrfPrivateIpsPortsMethodsAndNonAllowlist() {
        assertFalse(RelayWebSocketClient.isTargetAllowed("http://example.com", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://httpbin.org/post", "POST").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://localhost/admin", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://127.0.0.1/secret", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://10.0.0.1/internal", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://192.168.1.1/router", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://httpbin.org:8443/ip", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://user:pass@httpbin.org/ip", "GET").first)
        assertFalse(RelayWebSocketClient.isTargetAllowed("https://evil.example.org/", "GET").first)
    }
}
