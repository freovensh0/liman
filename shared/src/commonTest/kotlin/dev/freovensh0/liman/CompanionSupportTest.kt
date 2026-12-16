package dev.freovensh0.liman

import dev.freovensh0.liman.companion.ClipboardPayloadDto
import dev.freovensh0.liman.companion.byteSize
import dev.freovensh0.liman.companion.formatPairingCode
import dev.freovensh0.liman.companion.normalizeHost
import dev.freovensh0.liman.companion.parsePlatformKind
import dev.freovensh0.liman.companion.percentDecode
import dev.freovensh0.liman.companion.percentEncode
import dev.freovensh0.liman.companion.sanitizeFileName
import dev.freovensh0.liman.companion.toClipboardContent
import dev.freovensh0.liman.companion.toClipboardDto
import dev.freovensh0.liman.companion.transferKind
import dev.freovensh0.liman.core.model.ClipboardContent
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.core.model.TransferKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CompanionSupportTest {
    @Test
    fun normalizesHostInput() {
        assertEquals("100.64.0.7", normalizeHost(" http://100.64.0.7/ "))
        assertEquals("100.64.0.7", normalizeHost("https://100.64.0.7"))
        assertEquals("100.64.0.7", normalizeHost("100.64.0.7/"))
    }

    @Test
    fun sanitizesFileName() {
        assertEquals("dosya.txt", sanitizeFileName("klasor/dosya.txt"))
        assertEquals("rapor.pdf", sanitizeFileName("C:\\Users\\liman\\rapor.pdf"))
        assertEquals("not.txt", sanitizeFileName("not.txt"))
        assertEquals("dosya", sanitizeFileName(null))
        assertEquals("dosya", sanitizeFileName("   "))
        assertEquals("dosya", sanitizeFileName(".."))
        assertEquals("dosya", sanitizeFileName("klasor/"))
    }

    @Test
    fun parsesPlatformKinds() {
        assertEquals(PlatformKind.ANDROID, parsePlatformKind("ANDROID"))
        assertEquals(PlatformKind.WINDOWS, parsePlatformKind("windows"))
        assertEquals(PlatformKind.LINUX, parsePlatformKind("PlatformKind.LINUX"))
        assertEquals(PlatformKind.UNKNOWN, parsePlatformKind("darwin"))
    }

    @Test
    fun formatsSixDigitPairingCode() {
        assertEquals("000000", formatPairingCode(0))
        assertEquals("000042", formatPairingCode(42))
        assertEquals("999999", formatPairingCode(999999))
    }

    @Test
    fun clipboardDtoRoundTripsTextAndImage() {
        val text = ClipboardContent.Text("merhaba")
        val textDto = text.toClipboardDto()
        assertEquals(ClipboardPayloadDto(kind = "text", text = "merhaba"), textDto)
        assertEquals(text, textDto.toClipboardContent())
        assertEquals(TransferKind.CLIPBOARD_TEXT, text.transferKind())
        assertEquals(7L, text.byteSize())

        val image = ClipboardContent.Image("image/png", byteArrayOf(1, 2, 3, 4))
        val imageDto = image.toClipboardDto()
        assertEquals("image", imageDto.kind)
        assertEquals("image/png", imageDto.mimeType)
        assertEquals(image, imageDto.toClipboardContent())
        assertEquals(TransferKind.CLIPBOARD_IMAGE, image.transferKind())
        assertEquals(4L, image.byteSize())

        assertNull(ClipboardPayloadDto(kind = "text").toClipboardContent())
        assertNull(ClipboardPayloadDto(kind = "image", imageBase64 = "%%%").toClipboardContent())
        assertNull(ClipboardPayloadDto(kind = "other").toClipboardContent())
    }

    @Test
    fun percentEncodingRoundTripsUtf8FileName() {
        val name = "rapor & not 2026.txt"
        assertEquals(name, percentDecode(percentEncode(name)))
    }
}
