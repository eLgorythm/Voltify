package labs.oxfnd.voltify.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import labs.oxfnd.voltify.model.BatteryStats
import labs.oxfnd.voltify.data.local.BatteryEntry
import labs.oxfnd.voltify.data.local.BatteryDao
import kotlinx.coroutines.flow.emptyFlow

object BatteryRepository {
    private val _currentBatteryStats = MutableStateFlow(
        BatteryStats(
            level = 0, voltage = 0, currentNow = 0, estimatedCapacityMah = 0.0,
            chargeCounterUah = 0, batteryTemperature = 0f, isCharging = false,
            health = 0, deepSleepRatio = 0.0, cpuUsage = 0.0, cpuTemperature = 0.0f
        )
    )
    val currentBatteryStats: StateFlow<BatteryStats> = _currentBatteryStats

    private var batteryDao: BatteryDao? = null

    fun initDatabase(dao: BatteryDao) {
        batteryDao = dao
    }

    fun updateBatteryStats(stats: BatteryStats) {
        _currentBatteryStats.value = stats
    }

    fun getHistory(since: Long): Flow<List<BatteryEntry>> {
        return batteryDao?.getHistorySince(since) ?: emptyFlow()
    }

    suspend fun saveEntry(entry: BatteryEntry) {
        batteryDao?.insertEntry(entry)
    }
}