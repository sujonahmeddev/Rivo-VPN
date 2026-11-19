package app.rivo.vpn.net.subscription

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionClientTest {

    private val vmessJson = """{"v":"2","ps":"test-node","add":"example.com","port":"443","id":"12345678-1234-1234-1234-1234567890ab","aid":"0","net":"ws","path":"/x","tls":"tls","sni":"edge.example.com"}"""
    private val vmessLink = "vmess://" + java.util.Base64.getEncoder().encodeToString(vmessJson.toByteArray())

    @Test
    fun `plain text subscription parses links per line`() {
        val body = """
            # comment line
            $vmessLink
            hysteria2://hunter2@hy2.example.com:443?sni=hy2.example.com#hy2-node
        """.trimIndent()
        val result = SubscriptionClient.parseBody(body)
        assertTrue(result is SubscriptionFetchResult.Success)
        val success = result as SubscriptionFetchResult.Success
        assertEquals(2, success.configs.size)
        assertEquals(0, success.errorsEncountered)
    }

    @Test
    fun `base64 wrapped subscription decodes and parses`() {
        val wrapped = java.util.Base64.getEncoder().encodeToString("$vmessLink\n$vmessLink\n".toByteArray())
        val result = SubscriptionClient.parseBody(wrapped)
        assertTrue(result is SubscriptionFetchResult.Success)
        assertEquals(2, (result as SubscriptionFetchResult.Success).configs.size)
    }

    @Test
    fun `payload with no recognizable links fails explicitly`() {
        val result = SubscriptionClient.parseBody("just some text\nnothing parseable here\n")
        assertTrue(result is SubscriptionFetchResult.Failure)
        assertTrue((result as SubscriptionFetchResult.Failure).message.contains("No recognizable"))
    }

    @Test
    fun `empty subscription fails explicitly`() {
        assertTrue(SubscriptionClient.parseBody("   ") is SubscriptionFetchResult.Failure)
    }
}
