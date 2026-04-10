package labs.oxfnd.voltify.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BatteryDao {
    @Insert
    suspend fun insertEntry(entry: BatteryEntry)

    @Query("SELECT * FROM battery_history WHERE timestamp >= :since ORDER BY timestamp ASC")
    fun getHistorySince(since: Long): Flow<List<BatteryEntry>>

    @Query("DELETE FROM battery_history WHERE timestamp < :before")
    suspend fun cleanOldData(before: Long)
}