package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.ServerSocket
import java.net.Socket

/**
 * Regression tests for the socket-protection contract behind the recurring
 * "Could not exclude engine socket from the VPN interface (protect failed)" bug.
 *
 * The contract under test (see [BaseTunnelEngine.newProtectedSocket]):
 *  - protector returns false  → socket is closed, IOException, socket never used
 *  - protector throws         → socket is closed, IOException wrapping the cause
 *  - no protector installed   → non-loopback destinations refused before connecting
 *  - no protector + loopback  → allowed (loopback never enters the TUN)
 *  - protector returns true   → socket connects normally
 */
class SocketProtectionTest {

    /** Minimal engine exposing the protected-socket helpers for direct testing. */
    private class TestEngine : BaseTunnelEngine(Protocol.SOCKS_PROXY) {
        override suspend fun validateConfiguration(config: VpnConfig): ValidationResult = ValidationResult.ok()
        override suspend fun connect(config: VpnConfig): ConnectionResult = ConnectionResult(true)
        override suspend fun openStream(host: String, port: Int): TunnelStream =
            throw UnsupportedOperationException("not used in these tests")
        override suspend fun disconnect() = Unit

        fun connectProtected(host: String, port: Int, timeoutMs: Int): Socket = protectedSocket(host, port, timeoutMs)
        fun createProtected(description: String, host: String): Socket = newProtectedSocket(description, host)
    }

    @Test
    fun `protector returning false fails closed and closes the socket`() {
        val engine = TestEngine()
        var seen: Socket? = null
        engine.attachProtector { socket -> seen = socket; false }
        try {
            engine.createProtected("engine socket", "203.0.113.10")
            fail("expected IOException when protect() returns false")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("protect failed"))
        }
        assertTrue("the rejected socket must be closed, never reused", seen!!.isClosed)
    }

    @Test
    fun `protector throwing fails closed and closes the socket`() {
        val engine = TestEngine()
        var seen: Socket? = null
        engine.attachProtector { socket -> seen = socket; throw RuntimeException("boom") }
        try {
            engine.createProtected("engine socket", "203.0.113.10")
            fail("expected IOException when the protector throws")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("protector threw"))
            assertEquals("boom", expected.cause?.message)
        }
        assertTrue(seen!!.isClosed)
    }

    @Test
    fun `missing protector refuses non-loopback destinations before connecting`() {
        val engine = TestEngine() // no attachProtector call
        try {
            // 192.0.2.0/24 is TEST-NET-1 (RFC 5737): if the code tried to connect
            // instead of refusing up-front, this would block until the timeout.
            engine.connectProtected("192.0.2.1", 17521, timeoutMs = 60_000)
            fail("expected IOException when no protector is installed")
        } catch (expected: IOException) {
            assertTrue(expected.message!!.contains("No VPN socket protector is installed"))
        }
    }

    @Test
    fun `missing protector still allows loopback destinations`() = runBlocking {
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            val engine = TestEngine() // no protector: loopback is exempt by design
            val client = engine.connectProtected("127.0.0.1", server.localPort, timeoutMs = 5_000)
            client.use {
                assertTrue(it.isConnected)
                assertEquals(server.localPort, it.port)
            }
        }
    }

    @Test
    fun `protector returning true connects normally`() {
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            val engine = TestEngine()
            var protectedSocket: Socket? = null
            engine.attachProtector { socket -> protectedSocket = socket; true }
            val client = engine.connectProtected("127.0.0.1", server.localPort, timeoutMs = 5_000)
            client.use {
                assertTrue(it.isConnected)
                assertTrue("the very socket that was protected must be the one connected", protectedSocket === it)
            }
        }
    }

    @Test
    fun `protection happens before connect`() {
        ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1")).use { server ->
            val engine = TestEngine()
            var wasConnectedAtProtectTime: Boolean? = null
            engine.attachProtector { socket ->
                wasConnectedAtProtectTime = socket.isConnected
                true
            }
            engine.connectProtected("127.0.0.1", server.localPort, timeoutMs = 5_000).close()
            assertEquals(
                "VpnService.protect() must run on an unconnected socket",
                false, wasConnectedAtProtectTime
            )
        }
    }
}
