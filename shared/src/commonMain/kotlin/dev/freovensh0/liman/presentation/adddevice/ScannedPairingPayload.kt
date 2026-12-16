package dev.freovensh0.liman.presentation.adddevice

import dev.freovensh0.liman.companion.QrPairPayload

internal const val PAIR_URI_PREFIX = "liman://pair"

internal data class JoinFormValues(
    val host: String,
    val port: String,
    val code: String,
)

internal fun pairingPayloadToJoinForm(raw: String): JoinFormValues? {
    val payload = extractPairPayload(raw) ?: return null
    val host = payload.host.trim()
    val code = payload.code.trim()
    val valid = host.isNotEmpty() &&
        payload.port in 1..65535 &&
        code.length == 6 &&
        code.all { char -> char.isDigit() }
    if (!valid) return null
    return JoinFormValues(host = host, port = payload.port.toString(), code = code)
}

internal fun extractPairPayload(raw: String): QrPairPayload? {
    val trimmed = raw.trim()
    val start = trimmed.indexOf(PAIR_URI_PREFIX)
    if (start < 0) return null
    val candidate = trimmed.substring(start)
        .takeWhile { char -> !char.isWhitespace() }
    return QrPairPayload.parse(candidate)
}
