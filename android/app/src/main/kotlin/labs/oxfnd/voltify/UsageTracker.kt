package labs.oxfnd.voltify.util

import android.app.usage.UsageStatsManager
import android.content.Context
import labs.oxfnd.voltify.model.AppUsageInfo
import java.util.*

class UsageTracker(private val context: Context) {
    
    fun getAppUsageStats(): List<Pair<String, Long>> {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1)
        
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            calendar.timeInMillis,
            System.currentTimeMillis()
        )
        
        return stats.map { it.packageName to it.totalTimeInForeground }.sortedByDescending { it.second }
    }

    fun getDetailedAppUsage(): List<AppUsageInfo> {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val calendar = Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, -1)

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            calendar.timeInMillis,
            System.currentTimeMillis()
        )

        return stats.filter { it.totalTimeInForeground > 0 }
            .map { 
                AppUsageInfo(
                    packageName = it.packageName,
                    foregroundTimeMs = it.totalTimeInForeground,
                    estimatedDrainMah = (it.totalTimeInForeground / 3600000.0) * 250.0 // Estimasi 250mAh/jam penggunaan aktif
                )
            }.sortedByDescending { it.estimatedDrainMah }
    }

    fun getCpuTemperature(): Float {
        // Mengakses file sistem untuk suhu CPU (bervariasi tiap perangkat)
        // Implementasi sederhana sebagai placeholder
        return 35.5f 
    }
}