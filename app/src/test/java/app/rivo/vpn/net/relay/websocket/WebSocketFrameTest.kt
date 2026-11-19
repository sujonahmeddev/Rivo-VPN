package app.rivo.vpn.net.relay.websocket

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebSocketFrameTest {

    @Test
    fun `client frames are masked and round-trip through the decoder`() {
        val payload = ByteArray(300) { (it * 31 + 7).toByte() }
        val frame = encodeFrame(payload, opcode = 0x2)
        assertEquals(0x2, frame[0].toInt() and 0x0F)
        assertTrue((frame[1].toInt() and 0x80) != 0) // client mask bit set

        var cursor = 0
        val reader: (Int) -> ByteArray = { n -> ByteArray(n).also { chunk -> System.arraycopy(frame, cursor, chunk, 0, n); cursor += n } }
        val (fin, opcode, decoded) = decodeFrame(reader)
        assertTrue(fin)
        assertEquals(0x2, opcode)
        assertArrayEquals(payload, decoded)
    }

    @Test
    fun `short frames fit the 126-byte extended length path`() {
        val payload = ByteArray(200) { it.toByte() }
        val frame = encodeFrame(payload, opcode = 0x2)
        var cursor = 0
        val reader: (Int) -> ByteArray = { n -> ByteArray(n).also { chunk -> System.arraycopy(frame, cursor, chunk, 0, n); cursor += n } }
        val (fin, opcode, decoded) = decodeFrame(reader)
        assertTrue(fin)
        assertEquals(0x2, opcode)
        assertArrayEquals(payload, decoded)
    }

    @Test
    fun `expectedAccept matches the RFC 6455 example`() {
        // RFC 6455 §1.3 example
        assertEquals("s3pPLMBiTxaQ9kYGzzhZRbK+xOo=",
            WebSocketTransport.expectedAccept("dGhlIHNhbXBsZSBub25jZQ=="))
        assertTrue(WebSocketTransport.verifyAccept("dGhlIHNhbXBsZSBub25jZQ==", "s3pPLMBiTxaQ9kYGzzhZRbK+xOo="))
    }
}
