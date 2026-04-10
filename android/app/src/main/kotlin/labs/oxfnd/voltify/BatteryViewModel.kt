package labs.oxfnd.voltify.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import labs.oxfnd.voltify.data.BatteryRepository
import labs.oxfnd.voltify.model.BatteryStats
import labs.oxfnd.voltify.ui.TimeRange
import labs.oxfnd.voltify.ui.MetricType
import labs.oxfnd.voltify.data.local.BatteryEntry

class BatteryViewModel : ViewModel() {
    val batteryStats: StateFlow<BatteryStats> = BatteryRepository.currentBatteryStats
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000), // Keep the flow active for 5 seconds after last collector
            initialValue = BatteryRepository.currentBatteryStats.value
        )

    private val _selectedRange = MutableStateFlow(TimeRange.H24)
    val selectedRange: StateFlow<TimeRange> = _selectedRange

    private val _selectedMetric = MutableStateFlow(MetricType.LEVEL)
    val selectedMetric: StateFlow<MetricType> = _selectedMetric

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val chartData: StateFlow<List<Float>> = combine(_selectedRange, _selectedMetric) { range, metric ->
        range to metric
    }.flatMapLatest { (range, metric) ->
        val since = System.currentTimeMillis() - when(range) {
            TimeRange.H24 -> 24 * 3600_000L
            TimeRange.D7 -> 7 * 24 * 3600_000L
            TimeRange.D30 -> 30 * 24 * 3600_000L
        }
        BatteryRepository.getHistory(since).map { history ->
            extractMetric(history, metric)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun extractMetric(history: List<BatteryEntry>, metric: MetricType): List<Float> {
        return when (metric) {
            MetricType.LEVEL -> history.map { it.level }
            MetricType.TEMP -> history.map { it.temperature }
            MetricType.SPEED -> history.map { Math.abs(it.currentNow) }
            MetricType.DRAIN -> {
                if (history.size < 2) return emptyList()
                history.zipWithNext { a, b ->
                    val levelDiff = a.level - b.level
                    val timeDiffHours = (b.timestamp - a.timestamp) / 3600000f
                    if (timeDiffHours > 0) (levelDiff / timeDiffHours).coerceAtLeast(0f) else 0f
                }
            }
        }
    }

    fun setTimeRange(range: TimeRange) {
        _selectedRange.value = range
    }

    fun setMetric(metric: MetricType) {
        _selectedMetric.value = metric
    }
}