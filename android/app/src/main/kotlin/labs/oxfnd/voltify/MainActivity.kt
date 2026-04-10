package labs.oxfnd.voltify

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import labs.oxfnd.voltify.ui.DashboardScreen
import labs.oxfnd.voltify.ui.theme.VoltifyTheme
import labs.oxfnd.voltify.service.BatteryMonitorService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Memulai Service Pemantauan Baterai
        startBatteryService()

        setContent {
            VoltifyTheme {
                DashboardScreen()
            }
        }
    }

    private fun startBatteryService() {
        val intent = Intent(this, BatteryMonitorService::class.java)
        startForegroundService(intent)
    }
}