package dev.freovensh0.liman.platform

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

fun encodeQr(text: String): List<BooleanArray> {
    val matrix = QRCodeWriter().encode(
        text,
        BarcodeFormat.QR_CODE,
        0,
        0,
        mapOf(EncodeHintType.MARGIN to 1),
    )
    return List(matrix.height) { y ->
        BooleanArray(matrix.width) { x -> matrix.get(x, y) }
    }
}
