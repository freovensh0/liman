package dev.freovensh0.liman.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.freovensh0.liman.ui.theme.LimanColors

private val DotGlyphs: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "10000", "11110", "00001", "00001", "11110"),
    '6' to listOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
)

private const val DigitGapCells = 1.2f
private const val GroupGapCells = 2.4f

@Composable
fun DotMatrixCode(
    code: String,
    modifier: Modifier = Modifier,
) {
    val characters = code.trim().uppercase().toList()
    val spoken = characters.joinToString(" ")
    Canvas(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = "Eslestirme kodu $spoken"
        }
    ) {
        if (characters.isEmpty()) return@Canvas

        var cursor = 0f
        val placed = ArrayList<Pair<Char, Float>>(characters.size)
        characters.forEachIndexed { index, char ->
            if (index == 3) cursor += GroupGapCells
            placed += char to cursor
            cursor += 5f + DigitGapCells
        }
        val totalColumns = cursor - DigitGapCells
        val cell = minOf(size.width / totalColumns, size.height / 7f)
        val offsetX = (size.width - cell * totalColumns) / 2f
        val offsetY = (size.height - cell * 7f) / 2f
        val radius = cell * 0.32f
        val dotColor = LimanColors.TextPrimary

        placed.forEach { (char, startColumn) ->
            val rows = DotGlyphs[char] ?: return@forEach
            for (row in 0 until 7) {
                for (column in 0 until 5) {
                    if (rows[row][column] == '1') {
                        drawCircle(
                            color = dotColor,
                            radius = radius,
                            center = Offset(
                                x = offsetX + (startColumn + column + 0.5f) * cell,
                                y = offsetY + (row + 0.5f) * cell,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QrCodeView(
    matrix: List<BooleanArray>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White)
            .padding(12.dp)
            .clearAndSetSemantics {
                contentDescription = "Eslestirme QR kodu"
            }
    ) {
        val rows = matrix.size
        if (rows == 0) return@Canvas
        val columns = matrix.maxOf { it.size }
        if (columns == 0) return@Canvas
        val cell = kotlin.math.floor(minOf(size.width / columns, size.height / rows))
        if (cell < 1f) return@Canvas
        val offsetX = kotlin.math.floor((size.width - cell * columns) / 2f)
        val offsetY = kotlin.math.floor((size.height - cell * rows) / 2f)
        matrix.forEachIndexed { y, row ->
            row.forEachIndexed { x, dark ->
                if (dark) {
                    drawRect(
                        color = Color.Black,
                        topLeft = Offset(offsetX + x * cell, offsetY + y * cell),
                        size = Size(cell, cell),
                    )
                }
            }
        }
    }
}
