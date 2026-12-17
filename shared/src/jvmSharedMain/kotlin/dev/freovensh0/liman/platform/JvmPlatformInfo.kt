package dev.freovensh0.liman.platform

import dev.freovensh0.liman.core.model.PlatformInfo
import dev.freovensh0.liman.core.model.PlatformKind
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

const val DEFAULT_SERVER_PORT = 47800

open class JvmPlatformInfo(
    override val kind: PlatformKind,
    override val deviceName: String,
    override val serverPort: Int = DEFAULT_SERVER_PORT,
) : PlatformInfo {
    override val localAddresses: List<String>
        get() = localIpv4Addresses()
}

fun localIpv4Addresses(): List<String> = runCatching {
    NetworkInterface.getNetworkInterfaces()
        .asSequence()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.asSequence() }
        .filterIsInstance<Inet4Address>()
        .filter { !it.isLoopbackAddress }
        .mapNotNull { it.hostAddress }
        .distinct()
        .sortedBy { if (isTailscaleAddress(it)) 0 else 1 }
        .toList()
}.getOrDefault(emptyList())

fun tailscaleIpv4Addresses(): List<String> = runCatching {
    NetworkInterface.getNetworkInterfaces()
        .asSequence()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.asSequence() }
        .filterIsInstance<Inet4Address>()
        .filter { !it.isLoopbackAddress }
        .mapNotNull { it.hostAddress }
        .filter(::isTailscaleAddress)
        .distinct()
        .toList()
}.getOrDefault(emptyList())

internal fun isTailscaleAddress(address: String): Boolean {
    val parts = address.split('.')
    if (parts.size != 4) return false
    val first = parts[0].toIntOrNull() ?: return false
    val second = parts[1].toIntOrNull() ?: return false
    return first == 100 && second in 64..127
}

fun defaultHostName(): String = runCatching {
    InetAddress.getLocalHost().hostName.takeIf { it.isNotBlank() }
}.getOrNull() ?: "liman-device"
