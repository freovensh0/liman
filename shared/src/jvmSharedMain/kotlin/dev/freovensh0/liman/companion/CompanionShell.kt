package dev.freovensh0.liman.companion

import java.io.File
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class CompanionShells {
    private val sessions = ConcurrentHashMap<String, ShellSession>()

    suspend fun execute(
        ownerDeviceId: String,
        sessionId: String?,
        command: String,
    ): ShellResponseDto = withContext(Dispatchers.IO) {
        val id = sessionId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val session = sessions.computeIfAbsent("$ownerDeviceId:$id") { ShellSession(id, initialCwd()) }
        session.mutex.withLock {
            if (command.isBlank()) {
                ShellResponseDto(id, "", 0, session.cwd.toString())
            } else {
                val result = runCommand(session, command)
                ShellResponseDto(id, result.output, result.exitCode, session.cwd.toString())
            }
        }
    }

    private fun initialCwd(): Path {
        val userHome = System.getProperty("user.home")?.takeIf { it.isNotBlank() }
        val candidate = userHome?.let { Paths.get(it) } ?: Paths.get(".").toAbsolutePath()
        return candidate.toAbsolutePath().normalize()
    }

    private fun runCommand(session: ShellSession, command: String): CommandResult {
        val windows = osName().contains("win")
        val marker = "__LIMAN_${UUID.randomUUID().toString().replace("-", "")}__"
        val builder = if (windows) {
            ProcessBuilder("cmd.exe", "/D", "/S", "/C", command)
        } else {
            val script = buildString {
                appendLine(command)
                appendLine("__liman_ec=\$?")
                appendLine("printf '\\n%s\\t%s\\t%s\\n' '$marker' \"\$(pwd -P)\" \"\$__liman_ec\"")
            }
            ProcessBuilder(posixShell(), "-c", script)
        }
        builder.directory(session.cwd.toFile())
        builder.redirectErrorStream(true)
        val process = try {
            builder.start()
        } catch (error: Throwable) {
            return CommandResult(
                output = error.message?.takeIf { it.isNotBlank() } ?: "Komut baslatilamadi",
                exitCode = 127,
            )
        }
        runCatching { process.outputStream.close() }
        val output = StringBuilder()
        var truncated = false
        val reader = Thread {
            process.inputStream.bufferedReader(Charsets.UTF_8).use { stream ->
                val buffer = CharArray(4096)
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    synchronized(output) {
                        val remaining = MAX_OUTPUT_CHARS - output.length
                        if (remaining > 0) {
                            output.append(buffer, 0, minOf(count, remaining))
                            if (count > remaining) truncated = true
                        } else {
                            truncated = true
                        }
                    }
                }
            }
        }.apply {
            isDaemon = true
            start()
        }
        val finished = process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            process.waitFor(1, TimeUnit.SECONDS)
        }
        reader.join(1_000)
        val raw = synchronized(output) { output.toString() }
        if (windows) {
            val text = buildString {
                append(raw)
                if (truncated) append("\n[cikti kisaltildi]")
                if (!finished) append("\n[zaman asimi]")
            }
            return CommandResult(text, if (finished) process.exitValue() else 124)
        }
        val markerPrefix = "\n$marker\t"
        val markerIndex = raw.lastIndexOf(markerPrefix)
        if (markerIndex < 0) {
            val text = buildString {
                append(raw)
                if (truncated) append("\n[cikti kisaltildi]")
                if (!finished) append("\n[zaman asimi]")
            }
            return CommandResult(text, if (finished) process.exitValue() else 124)
        }
        val lineEnd = raw.indexOf('\n', markerIndex + 1).let { if (it < 0) raw.length else it }
        val markerLine = raw.substring(markerIndex + 1, lineEnd)
        val parts = markerLine.split('\t')
        val cwd = parts.getOrNull(1)?.takeIf { it.isNotBlank() }
        val exitCode = parts.getOrNull(2)?.toIntOrNull() ?: if (finished) process.exitValue() else 124
        if (cwd != null) {
            runCatching { session.cwd = Paths.get(cwd).toAbsolutePath().normalize() }
        }
        val text = buildString {
            append(raw.substring(0, markerIndex))
            if (truncated) append("\n[cikti kisaltildi]")
            if (!finished) append("\n[zaman asimi]")
        }
        return CommandResult(text, exitCode)
    }

    private fun posixShell(): String =
        listOf("/system/bin/sh", "/bin/sh", "/usr/bin/sh", "sh").firstOrNull { candidate ->
            !candidate.contains('/') || File(candidate).canExecute()
        } ?: "sh"

    private fun osName(): String = System.getProperty("os.name").orEmpty().lowercase()

    private class ShellSession(
        val id: String,
        @Volatile var cwd: Path,
    ) {
        val mutex = Mutex()
    }

    private data class CommandResult(
        val output: String,
        val exitCode: Int,
    )

    private companion object {
        const val TIMEOUT_SECONDS = 20L
        const val MAX_OUTPUT_CHARS = 512 * 1024
    }
}
