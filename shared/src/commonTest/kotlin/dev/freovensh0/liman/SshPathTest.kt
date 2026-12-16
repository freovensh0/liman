package dev.freovensh0.liman

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.ssh.SshAuth
import dev.freovensh0.liman.ssh.sftpChildPath
import dev.freovensh0.liman.ssh.sftpDisplayPath
import dev.freovensh0.liman.ssh.sftpParentPath
import dev.freovensh0.liman.ssh.toSshTarget
import kotlin.test.Test
import kotlin.test.assertEquals

class SshPathTest {
    @Test
    fun entersChildUnderHomeAndAbsolutePaths() {
        assertEquals("etc", sftpChildPath(".", "etc"))
        assertEquals("./etc/nginx", sftpChildPath("./etc", "nginx"))
        assertEquals("/var/log", sftpChildPath("/var", "log"))
        assertEquals("/", sftpChildPath("/", "/"))
    }

    @Test
    fun movesUpUntilHomeAndRoot() {
        assertEquals(".", sftpParentPath("."))
        assertEquals(".", sftpParentPath("./etc"))
        assertEquals("./etc", sftpParentPath("./etc/nginx"))
        assertEquals("/", sftpParentPath("/"))
        assertEquals("/", sftpParentPath("/home"))
        assertEquals("/home", sftpParentPath("/home/deploy"))
        assertEquals(".", sftpParentPath("deploy"))
    }

    @Test
    fun displaysHomeAsTilde() {
        assertEquals("~", sftpDisplayPath("."))
        assertEquals("./etc", sftpDisplayPath("./etc"))
        assertEquals("/var/log", sftpDisplayPath("/var/log"))
    }

    @Test
    fun mapsDeviceToSshTargetWithDefaults() {
        val base = Device(
            id = "id",
            name = "VPS",
            kind = DeviceKind.SSH,
            platform = PlatformKind.LINUX,
            host = "100.64.0.2",
            port = 47800,
            token = null,
            opencodeUrl = null,
            sshUser = null,
            sshPort = null,
            lastSeenAt = null,
            createdAt = 0L,
            updatedAt = 0L,
        )
        val fallback = base.toSshTarget()
        assertEquals("100.64.0.2", fallback.host)
        assertEquals(22, fallback.port)
        assertEquals("root", fallback.username)
        assertEquals(SshAuth.DefaultKeys, fallback.auth)

        val configured = base.copy(sshUser = "deploy", sshPort = 2222).toSshTarget()
        assertEquals(2222, configured.port)
        assertEquals("deploy", configured.username)
    }
}
