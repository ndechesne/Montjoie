package app.montjoie.support

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class DeviceInfoTest {
    @Test
    fun reportIsKeyValueLines() {
        assertEquals("App: Montjoie 0.1.0\nAndroid: 16 (API 36)", DeviceInfo.report("App" to "Montjoie 0.1.0", "Android" to "16 (API 36)"))
    }

    @Test
    fun issueUrlEmbedsInfoInCodeBlock() {
        val info = DeviceInfo.report("Device" to "samsung SM-S931B (pa1q)", "Settings" to "units METRIC & more")
        val url = DeviceInfo.issueUrl(info)
        assertTrue(url.startsWith("https://github.com/ndechesne/Montjoie/issues/new?body="))
        // Spaces must be %20 (GitHub shows '+' literally in some cases), '&' must be escaped.
        val query = url.substringAfter("?body=")
        assertFalse(query.contains(' ') || query.contains('+') || query.contains('&'))
        val body = URLDecoder.decode(query, "UTF-8")
        assertTrue(body.contains("**Device information**\n```\n$info\n```"))
    }
}
