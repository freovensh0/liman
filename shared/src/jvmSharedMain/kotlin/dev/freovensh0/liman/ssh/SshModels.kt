package dev.freovensh0.liman.ssh

import java.io.File

sealed interface SshAuth {
    data object DefaultKeys : SshAuth

    data class KeyFile(
        val path: String,
        val passphrase: String? = null,
    ) : SshAuth

    data class Password(val password: String) : SshAuth
}

data class SshTarget(
    val host: String,
    val port: Int = 22,
    val username: String,
    val auth: SshAuth = SshAuth.DefaultKeys,
)

data class SftpEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedAt: Long?,
)

data class SshException(val userMessage: String, override val cause: Throwable? = null) : Exception(userMessage, cause)

fun defaultPrivateKeyPaths(): List<String> {
    val home = System.getProperty("user.home").orEmpty()
    if (home.isBlank()) return emptyList()
    val sshDir = File(home, ".ssh")
    return listOf("id_ed25519", "id_ecdsa", "id_rsa")
        .map { File(sshDir, it) }
        .filter { it.isFile }
        .map { it.absolutePath }
}

fun remoteChildPath(parent: String, name: String): String {
    val cleanParent = parent.trimEnd('/').ifEmpty { "/" }
    val cleanName = name.trimStart('/')
    return if (cleanParent == "/") "/$cleanName" else "$cleanParent/$cleanName"
}

fun splitRemotePath(path: String): Pair<String, String> {
    val normalized = path.trim().ifEmpty { "/" }
    val index = normalized.trimEnd('/').lastIndexOf('/')
    if (index <= 0) {
        val name = normalized.trim('/').ifEmpty { "/" }
        return "/" to name
    }
    val parent = normalized.substring(0, index).ifEmpty { "/" }
    val name = normalized.substring(index + 1)
    return parent to name
}
