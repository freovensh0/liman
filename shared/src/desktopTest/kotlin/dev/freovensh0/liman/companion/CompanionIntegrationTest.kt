package dev.freovensh0.liman.companion

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.freovensh0.liman.core.model.ClipboardAccess
import dev.freovensh0.liman.core.model.ClipboardContent
import dev.freovensh0.liman.core.model.DeviceKind
import dev.freovensh0.liman.core.model.FileStore
import dev.freovensh0.liman.core.model.IncomingFileWriter
import dev.freovensh0.liman.core.model.PickedFile
import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.core.model.PlatformKind
import dev.freovensh0.liman.core.model.TransferDirection
import dev.freovensh0.liman.core.model.TransferKind
import dev.freovensh0.liman.core.model.TransferStatus
import dev.freovensh0.liman.data.local.LimanDatabase
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.data.repository.SettingsRepository
import dev.freovensh0.liman.data.repository.TransferRepository
import java.io.File
import java.io.FileOutputStream
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okio.Source
import okio.source

class CompanionIntegrationTest {
    @Test
    fun pairClipboardFileAndRefreshBetweenTwoNodes(): Unit = runBlocking {
        val nodeA = TestNode("A", freePort())
        val nodeB = TestNode("B", freePort())
        val sourceDir = Files.createTempDirectory("liman-source").toFile()
        try {
            withTimeout(30_000) {
                nodeA.controller.start()
                nodeB.controller.start()
                nodeA.controller.start()
                assertEquals(CompanionServerStatus.Running(nodeA.port), nodeA.controller.serverStatus.value)
                assertEquals(CompanionServerStatus.Running(nodeB.port), nodeB.controller.serverStatus.value)

                val identityA = nodeA.controller.identity()
                val identityB = nodeB.controller.identity()
                assertEquals("A", identityA.name)
                assertEquals(PlatformKind.LINUX, identityA.platform)
                assertEquals(nodeA.port, identityA.serverPort)
                assertEquals(listOf("127.0.0.1"), identityA.addresses)
                assertEquals(identityA.deviceId, nodeA.settings.get(DEVICE_ID_SETTING_KEY))

                nodeA.controller.beginPairing()
                val session = nodeA.controller.pairingSession.value
                assertNotNull(session)
                assertEquals(6, session.code.length)
                assertTrue(session.code.all { it.isDigit() })
                assertTrue(session.qrText.startsWith("liman://pair?"))
                val parsed = QrPairPayload.parse(session.qrText)
                assertNotNull(parsed)
                assertEquals(identityA.deviceId, parsed.deviceId)
                assertEquals("127.0.0.1", parsed.host)
                assertEquals(nodeA.port, parsed.port)
                assertEquals(session.code, parsed.code)
                assertEquals(session.code, session.qrText.substringAfter("code=").substringBefore("&"))

                val wrongCode = if (session.code == "000000") "111111" else "000000"
                val rejected = nodeB.controller.claimPairing("127.0.0.1", nodeA.port, wrongCode)
                assertIs<PairingOutcome.Failure>(rejected)
                assertEquals("Kod gecersiz veya suresi dolmus", rejected.reason)
                assertNotNull(nodeA.controller.pairingSession.value)

                val outcome = nodeB.controller.claimPairing("http://127.0.0.1/", nodeA.port, session.code)
                assertIs<PairingOutcome.Success>(outcome)
                val deviceAOnB = outcome.device
                assertEquals(identityA.deviceId, deviceAOnB.id)
                assertEquals("A", deviceAOnB.name)
                assertEquals(DeviceKind.COMPANION, deviceAOnB.kind)
                assertEquals(PlatformKind.LINUX, deviceAOnB.platform)
                assertEquals("127.0.0.1", deviceAOnB.host)
                assertEquals(nodeA.port, deviceAOnB.port)
                assertNotNull(deviceAOnB.token)
                assertNull(nodeA.controller.pairingSession.value)

                val savedAOnB = nodeB.devices.getDevice(identityA.deviceId)
                assertEquals(deviceAOnB, savedAOnB)
                val deviceBOnA = nodeA.devices.getDevice(identityB.deviceId)
                assertNotNull(deviceBOnA)
                assertEquals("B", deviceBOnA.name)
                assertTrue(deviceBOnA.host == "127.0.0.1" || deviceBOnA.host == "localhost")
                assertEquals(nodeB.port, deviceBOnA.port)
                assertEquals(deviceAOnB.token, deviceBOnA.token)

                val reused = nodeB.controller.claimPairing("127.0.0.1", nodeA.port, session.code)
                assertIs<PairingOutcome.Failure>(reused)
                assertEquals("Kod gecersiz veya suresi dolmus", reused.reason)

                nodeB.clipboard.content = ClipboardContent.Text("merhaba liman")
                val clipboardSent = nodeB.controller.sendClipboard(deviceAOnB)
                assertIs<ActionOutcome.Success>(clipboardSent)
                assertEquals("Pano gonderildi", clipboardSent.message)
                assertEquals(ClipboardContent.Text("merhaba liman"), nodeA.clipboard.content)
                val sentClipboardHistory = nodeB.transfers.observeForDevice(deviceAOnB.id).first()
                assertTrue(
                    sentClipboardHistory.any {
                        it.direction == TransferDirection.SENT &&
                            it.kind == TransferKind.CLIPBOARD_TEXT &&
                            it.status == TransferStatus.COMPLETED &&
                            it.byteCount == "merhaba liman".encodeToByteArray().size.toLong()
                    },
                )

                val imageBytes = ByteArray(256) { (it and 0xFF).toByte() }
                nodeA.clipboard.content = ClipboardContent.Image("image/png", imageBytes)
                val imageSent = nodeA.controller.sendClipboard(deviceBOnA)
                assertIs<ActionOutcome.Success>(imageSent)
                assertEquals(ClipboardContent.Image("image/png", imageBytes), nodeB.clipboard.content)
                val imageHistory = nodeA.transfers.observeForDevice(identityB.deviceId).first()
                assertTrue(
                    imageHistory.any {
                        it.direction == TransferDirection.SENT &&
                            it.kind == TransferKind.CLIPBOARD_IMAGE &&
                            it.status == TransferStatus.COMPLETED &&
                            it.byteCount == imageBytes.size.toLong()
                    },
                )

                nodeB.clipboard.content = ClipboardContent.Text("uzak pano")
                val pulled = nodeA.controller.pullClipboard(deviceBOnA)
                assertIs<ActionOutcome.Success>(pulled)
                assertEquals("Pano alindi", pulled.message)
                assertEquals(ClipboardContent.Text("uzak pano"), nodeA.clipboard.content)
                val pullHistory = nodeA.transfers.observeForDevice(identityB.deviceId).first()
                assertTrue(
                    pullHistory.any {
                        it.direction == TransferDirection.RECEIVED &&
                            it.kind == TransferKind.CLIPBOARD_TEXT &&
                            it.status == TransferStatus.COMPLETED
                    },
                )

                val fileContent = "satir 1\nsatir 2\n".repeat(500)
                val sourceFile = File(sourceDir, "rapor & not.txt").apply { writeText(fileContent) }
                val picked = TempPickedFile(sourceFile)
                var lastSent = 0L
                var lastTotal: Long? = null
                val fileOutcome = nodeB.controller.sendFile(deviceAOnB, picked) { sent, total ->
                    lastSent = sent
                    lastTotal = total
                }
                assertIs<ActionOutcome.Success>(fileOutcome)
                assertTrue(fileOutcome.message.contains("rapor & not.txt"))
                assertEquals(sourceFile.length(), lastSent)
                assertEquals(sourceFile.length(), lastTotal)
                val receivedFile = nodeA.store.file(sourceFile.name)
                assertTrue(receivedFile.exists())
                assertEquals(fileContent, receivedFile.readText())
                val receivedHistory = nodeA.transfers.observeForDevice(identityB.deviceId).first()
                assertTrue(
                    receivedHistory.any {
                        it.direction == TransferDirection.RECEIVED &&
                            it.kind == TransferKind.FILE &&
                            it.status == TransferStatus.COMPLETED &&
                            it.displayName == sourceFile.name &&
                            it.byteCount == sourceFile.length()
                    },
                )
                val fileSentHistory = nodeB.transfers.observeForDevice(deviceAOnB.id).first()
                assertTrue(
                    fileSentHistory.any {
                        it.direction == TransferDirection.SENT &&
                            it.kind == TransferKind.FILE &&
                            it.status == TransferStatus.COMPLETED &&
                            it.byteCount == sourceFile.length()
                    },
                )

                val staleDevice = deviceAOnB.copy(name = "Eski ad")
                nodeB.devices.save(staleDevice)
                val refreshed = nodeB.controller.refreshDevice(staleDevice)
                assertIs<ActionOutcome.Success>(refreshed)
                assertEquals("Cevrimici", refreshed.message)
                val refreshedDevice = nodeB.devices.getDevice(identityA.deviceId)
                assertNotNull(refreshedDevice)
                assertEquals("A", refreshedDevice.name)
                assertNotNull(refreshedDevice.lastSeenAt)
                assertTrue(refreshedDevice.updatedAt >= staleDevice.updatedAt)

                val sharedText = nodeB.controller.sendSharedText(deviceAOnB, "paylasilan metin")
                assertIs<ActionOutcome.Success>(sharedText)
                assertEquals(ClipboardContent.Text("paylasilan metin"), nodeA.clipboard.content)

                val shellStart = nodeB.controller.executeShell(deviceAOnB, null, "pwd")
                assertIs<ShellOutcome.Success>(shellStart)
                val shellSession = shellStart.execution.sessionId
                assertTrue(shellSession.isNotBlank())
                assertTrue(shellStart.execution.cwd.isNotBlank())
                assertEquals(shellStart.execution.output.trim(), shellStart.execution.cwd)

                val changedDir = nodeB.controller.executeShell(deviceAOnB, shellSession, "cd / && pwd")
                assertIs<ShellOutcome.Success>(changedDir)
                assertEquals("/", changedDir.execution.cwd)
                assertEquals("/", changedDir.execution.output.trim())

                val echo = nodeB.controller.executeShell(deviceAOnB, shellSession, "printf 'merhaba'")
                assertIs<ShellOutcome.Success>(echo)
                assertEquals("merhaba", echo.execution.output)
                assertEquals(0, echo.execution.exitCode)

                val failing = nodeB.controller.executeShell(deviceAOnB, shellSession, "sh -c 'exit 3'")
                assertIs<ShellOutcome.Success>(failing)
                assertEquals(3, failing.execution.exitCode)

                val sshDevice = staleDevice.copy(kind = DeviceKind.SSH)
                assertIs<ActionOutcome.Failure>(nodeB.controller.refreshDevice(sshDevice))
                assertIs<ShellOutcome.Failure>(nodeB.controller.executeShell(sshDevice, null, "pwd"))

                nodeA.controller.cancelPairing()
                assertNull(nodeA.controller.pairingSession.value)
            }
        } finally {
            withContext(NonCancellable) {
                runCatching { nodeA.controller.stop() }
                runCatching { nodeB.controller.stop() }
                nodeA.closeResources()
                nodeB.closeResources()
            }
            sourceDir.deleteRecursively()
        }
    }

    @Test
    fun serverReportsFailureWhenPortIsInUse(): Unit = runBlocking {
        val port = freePort()
        val listener = ServerSocket(port)
        val node = TestNode("Busy", port)
        try {
            node.controller.start()
            val status = node.controller.serverStatus.value
            assertTrue(status is CompanionServerStatus.Failed)
        } finally {
            runCatching { node.controller.stop() }
            node.closeResources()
            listener.close()
        }
    }
}

private class TestNode(name: String, val port: Int) {
    val db: LimanDatabase = Room.inMemoryDatabaseBuilder<LimanDatabase>()
        .setDriver(BundledSQLiteDriver())
        .build()
    val devices = DeviceRepository(db.deviceDao())
    val transfers = TransferRepository(db.transferDao())
    val settings = SettingsRepository(db.settingDao())
    val clipboard = FakeClipboardAccess()
    val storeDir: File = Files.createTempDirectory("liman-store-$name").toFile()
    val store = FakeFileStore(storeDir)
    val platform = FakePlatformInfo(deviceName = name, serverPort = port)
    val controller = CompanionControllerImpl(
        deviceRepository = devices,
        transferRepository = transfers,
        settingsRepository = settings,
        clipboardAccess = clipboard,
        fileStore = store,
        platformInfo = platform,
    )

    fun closeResources() {
        controller.close()
        runCatching { db.close() }
        storeDir.deleteRecursively()
    }
}

private class FakeClipboardAccess(initial: ClipboardContent? = null) : ClipboardAccess {
    @Volatile
    var content: ClipboardContent? = initial

    override suspend fun read(): ClipboardContent? = content

    override suspend fun write(content: ClipboardContent) {
        this.content = content
    }
}

private class FakeFileStore(private val dir: File) : FileStore {
    override suspend fun createIncoming(fileName: String): IncomingFileWriter {
        val target = File(dir, fileName)
        return object : IncomingFileWriter {
            private val output = FileOutputStream(target)
            private var closed = false

            override suspend fun write(chunk: ByteArray) {
                output.write(chunk)
            }

            override suspend fun close(): String {
                if (!closed) {
                    output.flush()
                    output.close()
                    closed = true
                }
                return target.name
            }
        }
    }

    fun file(name: String): File = File(dir, name)
}

private class FakePlatformInfo(
    override val deviceName: String,
    override val serverPort: Int,
) : PlatformInfo {
    override val kind: PlatformKind = PlatformKind.LINUX
    override val localAddresses: List<String> = listOf("127.0.0.1")
}

private class TempPickedFile(private val file: File) : PickedFile {
    override val name: String = file.name
    override val sizeBytes: Long = file.length()
    override fun openSource(): Source = file.inputStream().source()
}

private fun freePort(): Int = ServerSocket(0).use { it.localPort }
