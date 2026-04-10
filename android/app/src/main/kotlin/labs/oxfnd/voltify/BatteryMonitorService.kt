package labs.oxfnd.voltify.service

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import labs.oxfnd.voltify.util.UsageTracker
import labs.oxfnd.voltify.model.BatteryStats
import labs.oxfnd.voltify.data.BatteryRepository
import labs.oxfnd.voltify.util.BatteryCalculator
import labs.oxfnd.voltify.data.local.AppDatabase
import labs.oxfnd.voltify.data.local.BatteryEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.os.SystemClock

class BatteryMonitorService : Service() {
    private lateinit var calculator: BatteryCalculator
    private lateinit var usageTracker: UsageTracker
    private val CHANNEL_ID = "BatteryMonitorChannel"
    private val serviceScope = CoroutineScope(Dispatchers.IO)
    
    private var lastSavedTimestamp = 0L
    private var lastSavedLevel = -1
    
    // Titik awal untuk perhitungan sesi (agar tidak menggunakan data akumulasi boot)
    private var sessionStartElapsedRealtime = 0L
    private var sessionStartUptimeMillis = 0L

    override fun onCreate() {
        super.onCreate()
        sessionStartElapsedRealtime = SystemClock.elapsedRealtime()
        sessionStartUptimeMillis = SystemClock.uptimeMillis()
        
        calculator = BatteryCalculator(this)
        val db = AppDatabase.getDatabase(this)
        BatteryRepository.initDatabase(db.batteryDao())
        
        createNotificationChannel()
        startForeground(1, createNotification("Memulai pemantauan..."))
        
        usageTracker = UsageTracker(this) // Initialize UsageTracker
        
        // Daftarkan receiver untuk perubahan baterai
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val stickyIntent = registerReceiver(batteryReceiver, filter)
        
        // Ambil data awal secara instan dari stickyIntent jika tersedia
        stickyIntent?.let { batteryReceiver.onReceive(this, it) }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            updateStats(intent)
        }
    }

    private fun updateStats(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val batteryPct = (level * 100 / scale.toFloat()).toInt()
        
        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugType = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || 
                         status == BatteryManager.BATTERY_STATUS_FULL
        
        val current = calculator.getCurrentNow()
        val remainingTime = calculator.getRemainingTimeMillis(isCharging)
        val estimatedCapacity = calculator.getEstimatedCapacityMah()
        val designCapacity = calculator.getDesignCapacity()
        val deepSleep = calculator.getDeepSleepPercentage(sessionStartElapsedRealtime, sessionStartUptimeMillis)
        val deepSleepMs = calculator.getDeepSleepTimeMs(sessionStartElapsedRealtime, sessionStartUptimeMillis)
        val sessionTimeMs = SystemClock.elapsedRealtime() - sessionStartElapsedRealtime
        
        val powerWatt = (voltage.toDouble() * current.toDouble()) / 1_000_000.0
        val healthPct = calculator.calculateHealthPercentage(estimatedCapacity, designCapacity)
        
        val chargingSpeed = calculator.getChargingSpeedCategory(current, isCharging)
        val chargingAdvice = calculator.getChargingHealthStatus(current, plugType, isCharging)
        
        val estimatedChargerWatt = if (isCharging) calculator.getEstimatedChargerWattage(powerWatt) else 0.0
        val isBottlenecked = if (isCharging) calculator.detectBottleneck(powerWatt, plugType) else false

        val statusLabel = if (isCharging) "Mengisi" else "Mengosongkan"
        val timeLabel = if (remainingTime > 0) "${remainingTime / 60000}m lagi" else "--"
        
        updateNotification("$statusLabel: ${current}mA | Sisa: $timeLabel | Level: $batteryPct%")

        val stats = BatteryStats(
            level = batteryPct,
            voltage = voltage,
            currentNow = current,
            estimatedCapacityMah = estimatedCapacity,
            chargeCounterUah = 0,
            batteryTemperature = temperature,
            isCharging = isCharging,
            health = health,
            deepSleepRatio = deepSleep,
            cpuTemperature = usageTracker.getCpuTemperature(),
            remainingTimeMs = remainingTime,
            powerWatt = powerWatt,
            chargePlugType = plugType,
            chargingSpeedCategory = chargingSpeed,
            chargingAdvice = chargingAdvice,
            healthPercentage = healthPct,
            designCapacityMah = designCapacity.toInt(),
            deepSleepTimeMs = deepSleepMs,
            topWakeApps = usageTracker.getAppUsageStats().take(3),
            detailedAppUsage = usageTracker.getDetailedAppUsage(),
            estimatedChargerWatt = estimatedChargerWatt,
            isBottlenecked = isBottlenecked,
            sessionTimeMs = sessionTimeMs
        )
        BatteryRepository.updateBatteryStats(stats)

        // Simpan ke Database jika level berubah atau sudah 5 menit berlalu
        val now = System.currentTimeMillis()
        if (batteryPct != lastSavedLevel || (now - lastSavedTimestamp) > 300_000) {
            serviceScope.launch {
                BatteryRepository.saveEntry(BatteryEntry(
                    timestamp = now,
                    level = batteryPct.toFloat(),
                    temperature = temperature,
                    currentNow = current.toFloat(),
                    isCharging = isCharging
                ))
                lastSavedLevel = batteryPct
                lastSavedTimestamp = now
            }
        }
    }

    private fun createNotification(content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Voltify Real-time")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(content: String) {
        val notification = createNotification(content)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(1, notification)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Statistik Baterai",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}