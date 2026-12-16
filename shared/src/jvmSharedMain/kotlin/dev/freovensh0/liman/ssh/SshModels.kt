package dev.freovensh0.liman.ssh

import java.io.File

fun defaultPrivateKeyPaths(): List<String> {
    val home = System.getProperty("user.home").orEmpty()
    if (home.isBlank()) return emptyList()
    val sshDir = File(home, ".ssh")
    return listOf("id_ed25519", "id_ecdsa", "id_rsa")
        .map { File(sshDir, it) }
        .filter { it.isFile }
        .map { it.absolutePath }
}
