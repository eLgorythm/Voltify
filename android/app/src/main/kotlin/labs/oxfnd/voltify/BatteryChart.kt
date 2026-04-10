package labs.oxfnd.voltify.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.nativeCanvas

@Composable
fun BatteryHistoryChart(
    data: List<Float>,
    minY: Float,
    maxY: Float,
    unit: String = "%",
    modifier: Modifier = Modifier.fillMaxWidth().height(200.dp)
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    
    // Konfigurasi padding agar label tidak terpotong
    val density = LocalDensity.current
    val verticalPadding = with(density) { 20.dp.toPx() }
    val horizontalPadding = with(density) { 40.dp.toPx() }
    
    Canvas(modifier = modifier.padding(16.dp)) {
        val chartWidth = size.width - horizontalPadding
        val chartHeight = size.height - verticalPadding
        val rangeY = (maxY - minY).coerceAtLeast(0.1f)
        
        // 1. Gambar Grid Horizontal & Label Persentase
        val gridLines = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        gridLines.forEach { percentage ->
            val y = chartHeight - (percentage * chartHeight)
            
            // Garis Grid
            drawLine(
                color = gridColor,
                start = Offset(horizontalPadding, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )
            
            // Label Y (Persentase)
            val labelValue = minY + (percentage * rangeY)
            drawContext.canvas.nativeCanvas.drawText(
                "${labelValue.toInt()}$unit",
                0f,
                y + 10f,
                Paint().apply {
                    color = labelColor
                    textSize = 10.sp.toPx()
                    typeface = Typeface.DEFAULT_BOLD
                }
            )
        }

        if (data.isEmpty()) return@Canvas

        // 2. Kalkulasi Jalur Grafik
        val path = Path()
        val xIncrement = chartWidth / (if (data.size > 1) data.size - 1 else 1).toFloat()

        data.forEachIndexed { index, value ->
            val x = horizontalPadding + (index * xIncrement)
            val y = chartHeight - ((value - minY) / rangeY * chartHeight).coerceIn(0f, chartHeight)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            
            // Gambar Titik Data
            drawCircle(color = primaryColor, radius = 3.dp.toPx(), center = Offset(x, y))
        }

        // 3. Gambar Garis Utama (Stroke)
        drawPath(
            path = path,
            color = primaryColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // 4. Gambar Efek Area (Gradient Fill)
        val fillPath = Path().apply {
            addPath(path)
            lineTo(horizontalPadding + (data.size - 1) * xIncrement, chartHeight)
            lineTo(horizontalPadding, chartHeight)
            close()
        }
        drawPath(fillPath, brush = Brush.verticalGradient(listOf(primaryColor.copy(alpha = 0.3f), Color.Transparent)))
    }
}