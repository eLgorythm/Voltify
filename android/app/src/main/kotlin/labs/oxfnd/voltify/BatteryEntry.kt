package labs.oxfnd.voltify.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "battery_history")
data class BatteryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val level: Float,
    val temperature: Float,
    val currentNow: Float,
    val isCharging: Boolean
)