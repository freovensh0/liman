package dev.freovensh0.liman

import dev.freovensh0.liman.ssh.remoteChildPath
import dev.freovensh0.liman.ssh.splitRemotePath
import kotlin.test.Test
import kotlin.test.assertEquals

class RemotePathTest {
    @Test
    fun joinsChildPathInsideRoot() {
        assertEquals("/hosts", remoteChildPath("/", "hosts"))
        assertEquals("/home/deploy/file.txt", remoteChildPath("/home/deploy/", "file.txt"))
    }

    @Test
    fun splitsRemoteParentAndName() {
        assertEquals("/home/deploy" to "file.txt", splitRemotePath("/home/deploy/file.txt"))
        assertEquals("/" to "file.txt", splitRemotePath("/file.txt"))
        assertEquals("/" to "/", splitRemotePath("/"))
    }
}
