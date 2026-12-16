package dev.freovensh0.liman

import dev.freovensh0.liman.ssh.SshAnsiFilter
import dev.freovensh0.liman.ssh.SshTerminalBuffer
import dev.freovensh0.liman.ssh.SshUtf8Decoder
import dev.freovensh0.liman.ssh.stripAnsiSequences
import kotlin.test.Test
import kotlin.test.assertEquals

class SshTerminalTextTest {
    @Test
    fun stripsCsiColourAndCursorSequences() {
        val raw = "\u001B[1;32mmerhaba\u001B[0m \u001B[2Kdunya"
        assertEquals("merhaba dunya", stripAnsiSequences(raw))
    }

    @Test
    fun stripsOscTitleTerminatedByBellAndStringTerminator() {
        assertEquals("ok", stripAnsiSequences("\u001B]0;pencere basligi\u0007ok"))
        assertEquals("son", stripAnsiSequences("\u001B]2;baslik\u001B\\son"))
    }

    @Test
    fun keepsFilterStateAcrossChunks() {
        val filter = SshAnsiFilter()
        assertEquals("", filter.strip("\u001B["))
        assertEquals("", filter.strip("31"))
        assertEquals("", filter.strip("m"))
        assertEquals("kirmizi", filter.strip("kirmizi"))
        assertEquals("", filter.strip("\u001B]0;baslik"))
        assertEquals("ok", filter.strip("\u0007ok"))
    }

    @Test
    fun decodesUtf8SplitAcrossChunks() {
        val text = "ağb şube İstanbul"
        val decoder = SshUtf8Decoder()
        val decoded = buildString {
            text.encodeToByteArray().forEach { byte ->
                append(decoder.decode(byteArrayOf(byte)))
            }
        }
        assertEquals(text, decoded)
    }

    @Test
    fun carriageReturnRewritesCurrentLine() {
        val buffer = SshTerminalBuffer()
        buffer.append("ilk satir\nindirme %10\rindirme %100\n")
        assertEquals("ilk satir\nindirme %100\n", buffer.text())
    }

    @Test
    fun windowsLineEndingsDoNotEraseLine() {
        val buffer = SshTerminalBuffer()
        buffer.append("bir\r\niki\r\n")
        assertEquals("bir\niki\n", buffer.text())
    }

    @Test
    fun backspaceRemovesLastCharOnCurrentLine() {
        val buffer = SshTerminalBuffer()
        buffer.append("komut\b\b\b\n")
        assertEquals("ko\n", buffer.text())
    }

    @Test
    fun bufferKeepsOnlyBoundedTail() {
        val buffer = SshTerminalBuffer(maxChars = 10)
        buffer.append("0123456789abcdefghij")
        assertEquals("abcdefghij", buffer.text())
        assertEquals(10, buffer.length)
        buffer.clear()
        assertEquals("", buffer.text())
    }
}
