package com.eva.lead.capture.utils

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import com.eva.lead.capture.constants.AppConstants
import com.eva.lead.capture.data.local.PrefManagerImpl
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

data class DeviceInfo(
    val deviceId: String,
    val deviceName: String,
    val manufacturer: String,
    val platform: String,
    val model: String,
    val brand: String,
    val hardware: String,
    val device: String,
    val product: String,
    val androidVersion: String,
    val apiLevel: Int,
//    val buildNumber: String,
//    val buildId: String,
//    val board: String,
//    val bootloader: String,
//    val fingerprint: String,
//    val supportedAbis: List<String>,
    val language: String,
    val country: String
)

object DeviceInfoUtil {

    const val ANDROID_PHONE = "android_phone"
    const val ANDROID_TABLET = "android_tablet"
    const val ANDROID_TV = "android_tv"
    const val WEAR_OS = "wear_os"
    const val ANDROID_AUTOMOTIVE = "android_automtive"
    const val CHROME_OS = "chrome_os"
    const val ANDROID_EMULATOR = "android_emulator"
    fun getDeviceId(mcontext: Context): String {
        val prefManager = PrefManagerImpl(mcontext)
        var deviceId = prefManager.get(AppConstants.EVA_DEVICE_ID, "")

        if (deviceId.isNullOrEmpty()) {
            deviceId = UUID.randomUUID().toString()

            prefManager.put(AppConstants.EVA_DEVICE_ID, deviceId)
        }

        return deviceId
    }

    fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER ?: ""
        val model = Build.MODEL ?: ""

        return if (model.startsWith(manufacturer, true)) {
            model.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault())
                else it.toString()
            }
        } else {
            "$manufacturer $model"
        }
    }

    fun getDeviceBrand(): String {
        return Build.BRAND
    }

    private fun getDeviceInfo(mcontext: Context): DeviceInfo {
        return DeviceInfo(
            deviceId = getDeviceId(mcontext),
            deviceName = getDeviceName(),
            platform = getPlatform(mcontext),
            manufacturer = Build.MANUFACTURER ?: "",
            model = Build.MODEL ?: "",
            brand = Build.BRAND ?: "",
            hardware = Build.HARDWARE ?: "",
            device = Build.DEVICE ?: "",
            product = Build.PRODUCT ?: "",

            androidVersion = Build.VERSION.RELEASE ?: "",
            apiLevel = Build.VERSION.SDK_INT,

//            buildNumber = Build.DISPLAY ?: "",
//            buildId = Build.ID ?: "",
//            board = Build.BOARD ?: "",
//            bootloader = Build.BOOTLOADER ?: "",
//            fingerprint = Build.FINGERPRINT ?: "",
//
//            supportedAbis = Build.SUPPORTED_ABIS?.toList() ?: emptyList(),

            language = Locale.getDefault().language,
            country = Locale.getDefault().country
        )
    }

    fun getDeviceInfoString(mcontext: Context): String {
        val deviceInfo = getDeviceInfo(mcontext)

        return JSONObject().apply {

            put("device_id", deviceInfo.deviceId)
            put("device_name", deviceInfo.deviceName)
            put("platform", deviceInfo.platform)
            put("manufacturer", deviceInfo.manufacturer)
            put("model", deviceInfo.model)
            put("brand", deviceInfo.brand)
            put("hardware", deviceInfo.hardware)
            put("device", deviceInfo.device)
            put("product", deviceInfo.product)

            put("android_version", deviceInfo.androidVersion)
            put("api_level", deviceInfo.apiLevel)

//            put("build_number", deviceInfo.buildNumber)
//            put("build_id", deviceInfo.buildId)
//            put("board", deviceInfo.board)
//            put("bootloader", deviceInfo.bootloader)
//            put("fingerprint", deviceInfo.fingerprint)

//            put(
//                "supported_abis",
//                JSONArray(deviceInfo.supportedAbis)
//            )

//            put("language", deviceInfo.language)
//            put("country", deviceInfo.country)

        }.toString()
    }

    private fun getPlatform(context: Context): String {

        return when {

            isWearOS(context) -> WEAR_OS

            isAndroidTV(context) -> ANDROID_TV

            isAutomotive(context) -> ANDROID_AUTOMOTIVE

            isChromeOS(context) -> CHROME_OS

            isEmulator() -> ANDROID_EMULATOR

            isTablet(context) -> ANDROID_TABLET

            else -> ANDROID_PHONE
        }
    }


    private fun isAndroidTV(context: Context): Boolean {

        val uiModeManager =
            context.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager

        return uiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }

    private fun isWearOS(context: Context): Boolean {

        return context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_WATCH
        )
    }

    private fun isAutomotive(context: Context): Boolean {

        return context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_AUTOMOTIVE
        )
    }

    private fun isChromeOS(context: Context): Boolean {

        return context.packageManager.hasSystemFeature(
            "org.chromium.arc.device_management"
        )
    }

    private fun isTablet(context: Context): Boolean {
        return context.isTablet()
    }

    private fun isEmulator(): Boolean {

        return Build.FINGERPRINT.startsWith("generic") ||
                Build.MODEL.contains("Emulator", true) ||
                Build.MODEL.contains("Android SDK built for", true)
    }

}