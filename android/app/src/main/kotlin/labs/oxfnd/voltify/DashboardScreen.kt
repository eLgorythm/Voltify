package labs.oxfnd.voltify.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import android.os.BatteryManager
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.absoluteValue
import labs.oxfnd.voltify.ui.components.BatteryHistoryChart
import androidx.lifecycle.viewmodel.compose.viewModel
import labs.oxfnd.voltify.model.AppUsageInfo
import labs.oxfnd.voltify.ui.viewmodel.BatteryViewModel

enum class TimeRange(val label: String) { // Rentang waktu untuk grafik
    H24("24 Jam"), D7("7 Hari"), D30("30 Hari")
}

enum class MetricType(val label: String, val unit: String, val max: Float) {
    LEVEL("Level", "%", 100f),
    TEMP("Suhu", "°C", 60f),
    SPEED("Arus", "mA", 5000f),
    DRAIN("Drain", "%/h", 20f)
}

private fun formatMillis(ms: Long): String {
    if (ms <= 0L) return "0m"
    if (ms == -2L) return "Penuh"
    if (ms == -3L) return "Segera Isi Daya"
    if (ms < 0) return "--" // Untuk kasus error atau tidak terdeteksi
    
    val hours = ms / 3600000
    val minutes = Math.max(1, (ms % 3600000) / 60000) // Minimal 1 menit jika ms > 0
    return if (hours > 0) "${hours}j ${minutes}m" else "${minutes} menit"
}

private fun formatPlugType(type: Int): String {
    return when (type) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
        else -> "Baterai"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen() {
    val batteryViewModel: BatteryViewModel = viewModel()
    val batteryStats by batteryViewModel.batteryStats.collectAsState()
    val selectedRange by batteryViewModel.selectedRange.collectAsState()
    val selectedMetric by batteryViewModel.selectedMetric.collectAsState()
    val displayData by batteryViewModel.chartData.collectAsState()

    val sheetState = rememberModalBottomSheetState()
    var showUsageSheet by remember { mutableStateOf(false) }

     // Hitung rentang Y dinamis agar grafik tidak "flat"
    val (minY, maxY) = remember(displayData, selectedMetric) {
        if (displayData.isEmpty()) {
            0f to selectedMetric.max
        } else {
            val rawMin = displayData.minOrNull() ?: 0f
            val rawMax = displayData.maxOrNull() ?: selectedMetric.max
            val span = (rawMax - rawMin).coerceAtLeast(selectedMetric.max * 0.05f) // Minimal 5% span
            val padding = span * 0.2f
            
            val finalMin = if (selectedMetric == MetricType.LEVEL) (rawMin - padding).coerceAtLeast(0f) else rawMin - padding
            val finalMax = if (selectedMetric == MetricType.LEVEL) (rawMax + padding).coerceAtMost(100f) else rawMax + padding
            finalMin to finalMax
        }
    }

    // Warna Dinamis berdasarkan status
    val statusColor by animateColorAsState(
        targetValue = when {
            batteryStats.batteryTemperature > 42f -> Color(0xFFFF5252) // Panas (Merah)
            batteryStats.level < 20 -> Color(0xFFFFD740) // Drop/Warning (Kuning)
            else -> Color(0xFF00E676) // Sehat (Hijau)
        },
        label = "StatusColor"
    )

    Scaffold(
        topBar = { TopAppBar(title = { Text("Voltify", fontWeight = FontWeight.Bold) }) }
    ) { paddingValues ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = paddingValues,
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(span = { GridItemSpan(2) }) {
                val statusText = if (batteryStats.isCharging) {
                    "${batteryStats.chargingSpeedCategory} Charging (${batteryStats.currentNow.absoluteValue} mA)"
                } else {
                    "Mengosongkan (${batteryStats.currentNow.absoluteValue} mA)"
                }
                MainCard(
                    level = batteryStats.level, 
                    status = statusText,
                    subStatus = "Sisa waktu: ${formatMillis(batteryStats.remainingTimeMs)}",
                    advice = if (batteryStats.isBottlenecked) 
                        "⚠️ Bottleneck: Charger mendukung ~${batteryStats.estimatedChargerWatt.toInt()}W tapi device hanya menerima ${"%.1f".format(kotlin.math.abs(batteryStats.powerWatt))}W. Cek kabel!" 
                        else batteryStats.chargingAdvice,
                    isCharging = batteryStats.isCharging,
                    accentColor = if (batteryStats.isBottlenecked) Color(0xFFFF9800) else statusColor
                )
            }
            
            item(span = { GridItemSpan(2) }) {
                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Analisis Riwayat", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        
                        // Toggle Rentang Waktu
                        Row(Modifier.padding(vertical = 8.dp).horizontalScroll(rememberScrollState())) {
                            TimeRange.values().forEach { range ->
                                FilterChip(
                                    selected = selectedRange == range,
                                    onClick = { batteryViewModel.setTimeRange(range) },
                                    label = { Text(range.label) },
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                        }

                        // Toggle Jenis Metrik
                        Row(Modifier.padding(bottom = 8.dp).horizontalScroll(rememberScrollState())) {
                            MetricType.values().forEach { metric ->
                                FilterChip(
                                    selected = selectedMetric == metric,
                                    onClick = { batteryViewModel.setMetric(metric) },
                                    label = { Text(metric.label) },
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            }
                        }

                        BatteryHistoryChart(
                            data = displayData,
                            minY = minY,
                            maxY = maxY,
                            unit = selectedMetric.unit
                        )
                    }
                }
            }

            item { 
                val healthStatus = if (batteryStats.healthPercentage > 90) "Luar Biasa" else "Normal"
                InfoCard("Kesehatan", "${batteryStats.healthPercentage}%", healthStatus) 
            }
            item { InfoCard("Kapasitas", "${batteryStats.estimatedCapacityMah.toInt()} mAh", "dari ${batteryStats.designCapacityMah} mAh") }
            item { InfoCard("Suhu Baterai", "${batteryStats.batteryTemperature}°C", "Normal") }
            
            item(span = { GridItemSpan(2) }) {
                DeepSleepAnalysisCard(
                    ratio = batteryStats.deepSleepRatio.toFloat(),
                    duration = formatMillis(batteryStats.deepSleepTimeMs),
                    sessionTime = formatMillis(batteryStats.sessionTimeMs),
                    wakeApps = batteryStats.topWakeApps.take(3), // Ambil 3 aplikasi teratas
                    onClick = { showUsageSheet = true }
                )
            }
            
            item { InfoCard("Tegangan", "${batteryStats.voltage} mV", "Voltage") }
            item { 
                val wattLabel = if (batteryStats.isCharging) 
                    "Menerima ${"%.1f".format(kotlin.math.abs(batteryStats.powerWatt))}W" 
                    else "Keluar ${"%.1f".format(kotlin.math.abs(batteryStats.powerWatt))}W"
                InfoCard("Daya Aktual", wattLabel, "Real-time") 
            }
            item { InfoCard("Sumber Daya", formatPlugType(batteryStats.chargePlugType), "Status") }
        }

        if (showUsageSheet) {
            ModalBottomSheet(
                onDismissRequest = { showUsageSheet = false },
                sheetState = sheetState,
                containerColor = Color.Black // AMOLED detail
            ) {
                AppUsageDetailContent(batteryStats.detailedAppUsage)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUsageDetailContent(usage: List<AppUsageInfo>) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding()) {
        Text("Penggunaan Baterai Aplikasi", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(16.dp))
        usage.forEach { app ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.packageName.split(".").last(), fontWeight = FontWeight.SemiBold)
                    Text("Aktif: ${app.foregroundTimeMs / 60000} menit", style = MaterialTheme.typography.bodySmall)
                }
                Text(
                    "${app.estimatedDrainMah.toInt()} mAh", 
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeepSleepAnalysisCard(
    ratio: Float, 
    duration: String, 
    sessionTime: String,
    wakeApps: List<Pair<String, Long>>,
    onClick: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Analisis Deep Sleep", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Total Sesi: $sessionTime", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            Text("Waktu Deep Sleep: $duration", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.height(12.dp))
            
            // Grafik Awake vs Sleep (Horizontal Bar)
            Row(modifier = Modifier.fillMaxWidth().height(12.dp)) {
                Surface(
                    modifier = Modifier.weight(ratio.coerceAtLeast(1f)),
                    color = MaterialTheme.colorScheme.primary,
                    shape = MaterialTheme.shapes.extraSmall
                ) {}
                Spacer(modifier = Modifier.width(2.dp))
                Surface(
                    modifier = Modifier.weight((100f - ratio).coerceAtLeast(1f)),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                    shape = MaterialTheme.shapes.extraSmall
                ) {}
            }
            
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tidur: ${ratio.toInt()}%", fontSize = 11.sp)
                Text("Terbangun: ${(100 - ratio).toInt()}%", fontSize = 11.sp)
            }

            if (wakeApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text("Aplikasi yang Membangunkan Sistem:", fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                wakeApps.forEach { (pkg, time) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(pkg.split(".").last(), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text("${time / 60000}m", fontSize = 12.sp, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainCard(
    level: Int, 
    status: String, 
    subStatus: String, 
    advice: String = "", 
    isCharging: Boolean,
    accentColor: Color
) {
    // Animasi Pulse untuk Charging
    val infiniteTransition = rememberInfiniteTransition(label = "Pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Alpha"
    )

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (isCharging) accentColor.copy(alpha = 0.15f * pulseAlpha) 
                             else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        )
    ) {
        Column(
            modifier = Modifier.padding(24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "$level%", 
                fontSize = 64.sp, 
                fontWeight = FontWeight.ExtraBold,
                color = accentColor
            )
            Text(text = status, fontSize = 16.sp)
            Text(text = subStatus, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
            
            if (advice.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = advice,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = level / 100f,
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
            )
        }
    }
}

@Composable
fun InfoCard(title: String, value: String, subValue: String) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(subValue, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
        }
    }
}