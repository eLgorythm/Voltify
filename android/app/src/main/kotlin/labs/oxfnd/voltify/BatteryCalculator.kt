package labs.oxfnd.voltify.util

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock

class BatteryCalculator(private val context: Context) {
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    fun getCurrentNow(): Int {
        val now = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        // Banyak perangkat mengembalikan uA (microamps), beberapa mA.
        // Heuristik: Jika nilai > 50.000, kemungkinan besar itu uA.
        return if (Math.abs(now) > 50000) {
            now / 1000
        } else {
            now
        }
    }

    fun getEstimatedCapacityMah(): Double {
        val chargeCounter = Math.abs(batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).toDouble())
        val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).toDouble().coerceAtLeast(1.0)

        if (chargeCounter <= 0) return 5000.0 // Fallback ke standar umum

        // Koreksi Unit: Android mendefinisikan ini dalam µAh. 
        // Jika (counter / level * 100) / 1000 masih < 100, kemungkinan hardware memberikan mAh secara langsung.
        val rawEstimation = (chargeCounter / (level / 100.0))
        val estimationMah = if (rawEstimation < 500) rawEstimation else rawEstimation / 1000.0

        return if (estimationMah in 500.0..10000.0) estimationMah else 5000.0
    }

    /**
     * Mendapatkan kapasitas desain (mAh) asli dari sistem menggunakan refleksi.
     */
    fun getDesignCapacity(): Double {
        val powerProfileClass = "com.android.internal.os.PowerProfile"
        return try {
            val mPowerProfile = Class.forName(powerProfileClass)
                .getConstructor(Context::class.java)
                .newInstance(context)
            Class.forName(powerProfileClass)
                .getMethod("getBatteryCapacity")
                .invoke(mPowerProfile) as Double
        } catch (e: Exception) {
            5000.0 // Fallback jika refleksi gagal
        }
    }

    fun calculateHealthPercentage(actualCapacity: Double, designCapacity: Double): Int {
        if (designCapacity <= 0) return 100
        val capacityHealth = ((actualCapacity / designCapacity) * 100).toInt()

        return capacityHealth.coerceIn(50, 100)
    }

    fun getDeepSleepPercentage(startElapsed: Long, startUptime: Long): Double {
        val sessionElapsed = (SystemClock.elapsedRealtime() - startElapsed).toDouble()
        val sessionUptime = (SystemClock.uptimeMillis() - startUptime).toDouble()
        val sessionDeepSleep = sessionElapsed - sessionUptime
        
        return if (sessionElapsed > 0) (sessionDeepSleep / sessionElapsed) * 100.0 else 0.0
    }

    fun getDeepSleepTimeMs(startElapsed: Long, startUptime: Long): Long {
        val sessionElapsed = SystemClock.elapsedRealtime() - startElapsed
        val sessionUptime = SystemClock.uptimeMillis() - startUptime
        return (sessionElapsed - sessionUptime).coerceAtLeast(0L)
    }

    fun getEstimatedChargerWattage(powerWatt: Double): Double {
        val absPower = Math.abs(powerWatt)
        if (absPower < 0.5) return 0.0
        
        return when {
            absPower > 45.0 -> 65.0
            absPower > 30.0 -> 45.0
            absPower > 20.0 -> 33.0
            absPower > 16.0 -> 25.0
            absPower > 11.0 -> 18.0
            absPower > 8.0 -> 10.0
            absPower > 3.0 -> 5.0
            else -> 2.5 // Standar USB 2.0
        }
    }

    fun detectBottleneck(powerWatt: Double, plugType: Int): Boolean {
        val absPower = Math.abs(powerWatt)
        // Jika dicolok ke AC (kontak dinding) tapi daya < 4W, kemungkinan besar kabel/adaptor bermasalah
        // (Kecuali baterai sudah > 90% karena arus biasanya turun otomatis)
        val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return plugType == BatteryManager.BATTERY_PLUGGED_AC && absPower < 4.0 && level < 85
    }

    fun getChargingSpeedCategory(currentmA: Int, isCharging: Boolean): String {
        if (!isCharging) return ""
        val absCurrent = Math.abs(currentmA)
        return when {
            absCurrent >= 1500 -> "Fast"
            absCurrent >= 700 -> "Normal"
            else -> "Slow"
        }
    }

    fun getChargingHealthStatus(currentmA: Int, plugType: Int, isCharging: Boolean): String {
        if (!isCharging) return ""
        val absCurrent = Math.abs(currentmA)
        
        // Deteksi Kabel/Charger Bermasalah
        if (plugType == BatteryManager.BATTERY_PLUGGED_AC && absCurrent < 500) {
            return "⚠️ Kabel jelek atau charger tidak optimal"
        }
        if (plugType == BatteryManager.BATTERY_PLUGGED_USB && absCurrent < 200) {
            return "ℹ️ Port USB memberikan daya sangat rendah"
        }
        return ""
    }

    fun getRemainingTimeMillis(isCharging: Boolean): Long {
        val currentNowmA = Math.abs(getCurrentNow())

        // Arus di bawah 50mA terlalu fluktuatif untuk estimasi yang akurat
        if (currentNowmA < 50) return -1

        val level = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val estimatedTotal = getEstimatedCapacityMah()

        return if (isCharging) {
            val remainingPercent = (100 - level).coerceAtLeast(0)
            val mahNeeded = (remainingPercent / 100.0) * estimatedTotal
            ((mahNeeded / currentNowmA) * 3600000).toLong()
        } else {
            val mahAvailable = (level / 100.0) * estimatedTotal
            ((mahAvailable / currentNowmA) * 3600000).toLong()
        }
    }
}