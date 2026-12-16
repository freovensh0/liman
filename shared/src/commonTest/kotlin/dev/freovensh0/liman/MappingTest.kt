package dev.freovensh0.liman

import dev.freovensh0.liman.core.model.Device
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.data.repository.toDomain
import dev.freovensh0.liman.data.repository.toEntity
import kotlin.test.Test
import kotlin.test.assertEquals

class MappingTest {
    @Test
    fun deviceEntityRoundTripKeepsFields() {
        val device = Device(
            id = "device-1",
            name = "VPS",
            kind = DeviceKind.SSH,
            platform = PlatformKind.LINUX,
            host = "100.64.0.10",
            port = 47800,
            token = null,
            opencodeUrl = "http://100.64.0.10:4096",
            sshUser = "deploy",
            sshPort = 22,
            lastSeenAt = null,
            createdAt = 10L,
            updatedAt = 20L,
        )

        val restored = device.toEntity("local").toDomain()

        assertEquals(device, restored)
    }
}
