package dev.freovensh0.liman.presentation.adddevice

import dev.freovensh0.liman.companion.QrPairPayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScannedPairingPayloadTest {
    private val payload = QrPairPayload(
        host = "100.64.0.12",
        port = 47800,
        code = "482913",
        deviceId = "device-a",
        name = "Cachy OS & PC",
    )

    @Test
    fun mapsRawPayloadToJoinForm() {
        val form = pairingPayloadToJoinForm(payload.toUri())

        assertEquals("100.64.0.12", form?.host)
        assertEquals("47800", form?.port)
        assertEquals("482913", form?.code)
    }

    @Test
    fun extractsPayloadEmbeddedInSurroundingText() {
        val scanned = "  Liman eslestirme\n${payload.toUri()}\n"

        assertEquals(payload, extractPairPayload(scanned))
    }

    @Test
    fun rejectsForeignQrText() {
        assertNull(pairingPayloadToJoinForm("https://example.com/pair?host=x"))
        assertNull(extractPairPayload(""))
    }

    @Test
    fun rejectsInvalidPortAndCode() {
        assertNull(pairingPayloadToJoinForm(payload.copy(port = 0).toUri()))
        assertNull(pairingPayloadToJoinForm(payload.copy(port = 70000).toUri()))
        assertNull(pairingPayloadToJoinForm(payload.copy(code = "12345").toUri()))
        assertNull(pairingPayloadToJoinForm(payload.copy(code = "12345a").toUri()))
    }

    @Test
    fun rejectsEmptyHost() {
        assertNull(pairingPayloadToJoinForm(payload.copy(host = "  ").toUri()))
    }
}
