package com.mskaraoglu.passwordvault.security

import android.content.Context
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Root tespiti ve debug modu kontrolü.
 * Güvenlik ihlali durumunda kullanıcıyı uyarır.
 *
 * Uygulama root'lu cihazda çalışmaya devam eder (UX için),
 * ancak kullanıcı açıkça uyarılır.
 */
@Singleton
class RootDetector @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        private const val TAG = "RootDetector"
        private val ROOT_PATHS = arrayOf(
            "/system/app/Superuser.apk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/data/local/xbin/su",
            "/data/local/bin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/data/local/su",
            "/su/bin/su"
        )
        private val DANGEROUS_PACKAGES = arrayOf(
            "com.noshufou.android.su",
            "com.thirdparty.superuser",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "com.zachspong.temprootremovejb",
            "com.ramdroid.appquarantine",
            "com.topjohnwu.magisk"
        )
    }

    /**
     * Root tespiti yapar.
     * @return RootStatus nesnesi – tespit edilen tehditleri içerir.
     */
    fun detectRoot(): RootStatus {
        val threats = mutableListOf<String>()

        if (checkSuBinaries()) threats.add("SU binary dosyası bulundu")
        if (checkDangerousPackages()) threats.add("Root uygulaması yüklü")
        if (checkBuildTags()) threats.add("Test-keys build tespit edildi")
        if (checkRWPaths()) threats.add("Sistem dizini yazılabilir durumda")

        return RootStatus(
            isRooted = threats.isNotEmpty(),
            threats = threats
        )
    }

    /**
     * Debug modunu kontrol eder.
     */
    fun isDebugBuild(): Boolean {
        return try {
            val appInfo = context.packageManager.getApplicationInfo(
                context.packageName, 0
            )
            (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Emülatörde çalışıp çalışmadığını kontrol eder.
     */
    fun isEmulator(): Boolean {
        return (Build.FINGERPRINT.startsWith("generic")
                || Build.FINGERPRINT.startsWith("unknown")
                || Build.MODEL.contains("google_sdk")
                || Build.MODEL.contains("Emulator")
                || Build.MODEL.contains("Android SDK built for x86")
                || Build.MANUFACTURER.contains("Genymotion")
                || (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
                || "google_sdk" == Build.PRODUCT)
    }

    private fun checkSuBinaries(): Boolean {
        return ROOT_PATHS.any { path ->
            try {
                java.io.File(path).exists()
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun checkDangerousPackages(): Boolean {
        return DANGEROUS_PACKAGES.any { packageName ->
            try {
                context.packageManager.getPackageInfo(packageName, 0)
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun checkBuildTags(): Boolean {
        val buildTags = Build.TAGS
        return buildTags != null && buildTags.contains("test-keys")
    }

    private fun checkRWPaths(): Boolean {
        val paths = arrayOf("/system", "/system/bin", "/system/sbin", "/system/xbin",
            "/vendor/bin", "/sbin", "/etc")
        return paths.any { path ->
            try {
                val process = Runtime.getRuntime().exec("mount")
                val inputStream = process.inputStream
                val reader = inputStream.bufferedReader()
                var line: String?
                var found = false
                while (reader.readLine().also { line = it } != null) {
                    if (line!!.contains(path) && line!!.contains("rw")) {
                        found = true
                        break
                    }
                }
                reader.close()
                found
            } catch (e: Exception) {
                false
            }
        }
    }
}

data class RootStatus(
    val isRooted: Boolean,
    val threats: List<String>
)
