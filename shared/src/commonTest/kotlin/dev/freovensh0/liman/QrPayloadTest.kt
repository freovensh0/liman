package dev.freovensh0.liman

import dev.freovensh0.liman.companion.QrPairPayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class QrPayloadTest {
    @Test
    fun roundTripEncodesNameAndParses() {
        val payload = QrPairPayload(
            host = "100.64.0.12",
            port = 47800,
            code = "123456",
            deviceId = "device-a",
            name = "Cachy OS & PC",
        )

        val parsed = QrPairPayload.parse(payload.toUri())

        assertEquals(payload, parsed)
    }

    @Test
    fun rejectsForeignUri() {
        assertNotNull(QrPairPayload.parse("liman://pair?host=100.64.0.1&port=47800&code=123456&deviceId=x&name=y"))
        assertNull(QrPairPayload.parse("https://example.com/pair"))
    }
}
