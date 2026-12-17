package dev.freovensh0.liman.platform

import java.security.MessageDigest

fun sha256Hex(value: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(value.encodeToByteArray())
        .joinToString("") { byte -> "%02x".format(byte) }
