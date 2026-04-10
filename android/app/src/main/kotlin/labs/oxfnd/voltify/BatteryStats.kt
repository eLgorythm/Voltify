package labs.oxfnd.voltify.model

data class BatteryStats(
    val level: Int,
    val voltage: Int, // mV
    val currentNow: Int, // mA (positive for charging, negative for discharging)
    val estimatedCapacityMah: Double, // Actual estimated capacity in mAh
    val chargeCounterUah: Int, // Current charge in uAh
    val batteryTemperature: Float, // Battery temperature in Celsius
    val isCharging: Boolean,
    val health: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val deepSleepRatio: Double = 0.0,
    val cpuUsage: Double = 0.0, // Placeholder for now
    val cpuTemperature: Float = 0.0f, // CPU temperature in Celsius
    val remainingTimeMs: Long = -1, // Sisa waktu dalam milidetik
    val powerWatt: Double = 0.0,
    val chargePlugType: Int = -1,
    val chargingSpeedCategory: String = "",
    val chargingAdvice: String = "",
    val healthPercentage: Int = 100,
    val designCapacityMah: Int = 5000,
    val deepSleepTimeMs: Long = 0,
    val topWakeApps: List<Pair<String, Long>> = emptyList(),
    val detailedAppUsage: List<AppUsageInfo> = emptyList(),
    val estimatedChargerWatt: Double = 0.0, // Estimasi Watt charger
    val isBottlenecked: Boolean = false, // Deteksi bottleneck charger/kabel
    val sessionTimeMs: Long = 0 // Total waktu sejak boot terakhir
)

data class AppUsageInfo(
    val packageName: String,
    val foregroundTimeMs: Long,
    val estimatedDrainMah: Double
)