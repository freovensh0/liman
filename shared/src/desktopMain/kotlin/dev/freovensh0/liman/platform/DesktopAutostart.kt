package dev.freovensh0.liman.platform

import java.io.File

private val autostartFile: File
    get() {
        val base = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }
            ?: File(System.getProperty("user.home") ?: ".", ".config").absolutePath
        return File(base, "autostart/liman.desktop")
    }

private fun osName(): String = System.getProperty("os.name").orEmpty().lowercase()

private fun isWindows(): Boolean = osName().contains("win")

private fun isLinux(): Boolean = osName().contains("linux")

internal fun desktopAutostartState(): AutostartState = when {
    isLinux() -> AutostartState(supported = true, enabled = autostartFile.isFile)
    isWindows() -> AutostartState(supported = true, enabled = windowsAutostartEnabled())
    else -> AutostartState(supported = false, enabled = false)
}

internal fun setDesktopAutostart(enabled: Boolean): Boolean = when {
    isLinux() -> setLinuxAutostart(enabled)
    isWindows() -> setWindowsAutostart(enabled)
    else -> false
}

private fun setLinuxAutostart(enabled: Boolean): Boolean = runCatching {
    val file = autostartFile
    if (!enabled) {
        if (file.exists() && !file.delete()) return false
        return true
    }
    val command = launchCommand()
    if (command.isEmpty()) return false
    file.parentFile?.mkdirs()
    val exec = command.joinToString(" ") { desktopExecArg(it) }
    file.writeText(
        buildString {
            appendLine("[Desktop Entry]")
            appendLine("Type=Application")
            appendLine("Name=Liman")
            appendLine("Exec=$exec")
            appendLine("Terminal=false")
            appendLine("X-GNOME-Autostart-enabled=true")
        },
    )
    true
}.getOrDefault(false)

private fun launchCommand(): List<String> {
    val appPath = System.getProperty("jpackage.app-path")?.takeIf { it.isNotBlank() }
    if (appPath != null) return listOf(appPath)
    val info = ProcessHandle.current().info()
    val command = info.command().orElse("")
    if (command.isBlank()) return emptyList()
    val args = info.arguments().orElse(emptyArray())
    return listOf(command) + args
}

private fun desktopExecArg(arg: String): String {
    val escaped = arg
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("$", "\\$")
        .replace("`", "\\`")
    return if (arg.isEmpty() || arg.any { it.isWhitespace() || it == '\'' || it == '"' }) {
        "\"$escaped\""
    } else {
        escaped
    }
}

private fun windowsAutostartEnabled(): Boolean = runCatching {
    val process = ProcessBuilder(
        "reg",
        "query",
        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run",
        "/v",
        "Liman",
    ).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().use { it.readText() }
    process.waitFor()
    output.contains("Liman")
}.getOrDefault(false)

private fun setWindowsAutostart(enabled: Boolean): Boolean = runCatching {
    if (!enabled) {
        val process = ProcessBuilder(
            "reg",
            "delete",
            "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run",
            "/v",
            "Liman",
            "/f",
        ).redirectErrorStream(true).start()
        process.waitFor()
        return true
    }
    val command = launchCommand()
    if (command.isEmpty()) return false
    val commandLine = command.joinToString(" ") { arg ->
        if (arg.any { it.isWhitespace() }) "\"${arg.replace("\"", "\\\"")}\"" else arg
    }
    val process = ProcessBuilder(
        "reg",
        "add",
        "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run",
        "/v",
        "Liman",
        "/t",
        "REG_SZ",
        "/d",
        commandLine,
        "/f",
    ).redirectErrorStream(true).start()
    process.waitFor() == 0
}.getOrDefault(false)
