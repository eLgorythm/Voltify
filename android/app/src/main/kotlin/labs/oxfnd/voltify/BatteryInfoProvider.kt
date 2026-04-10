package labs.oxfnd.voltify.util

import android.content.Context
import android.os.BatteryManager

class BatteryInfoProvider(private val context: Context) {
    private val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    /**
     * Mendapatkan arus saat ini dalam mA. 
     * Nilai positif berarti pengisian, negatif berarti pengosongan.
     */
    fun getCurrentNow(): Long {
        return batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) / 1000
    }

    /**
     * Mendapatkan kapasitas baterai saat ini (mAh).
     */
    fun getChargeCounter(): Long {
        return batteryManager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) / 1000
    }

    /**
     * Mendapatkan kapasitas desain (mAh) menggunakan refleksi 
     * karena Android tidak menyediakan API publik langsung untuk ini.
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
            0.0
        }
    }
}