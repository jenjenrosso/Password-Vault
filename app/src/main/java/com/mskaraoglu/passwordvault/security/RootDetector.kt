package com.mskaraoglu.passwordvault.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Root tespiti ve debug modu kontrolü.
 *
 * False-positive (yanlış alarm) önlemek için:
 * - Yalnızca gerçek `su` binary dosyaları, bilinen root yönetim paketleri,
 *   `test-keys` build etiketi ve `/proc/mounts` üzerinden tam mount noktası eşleşmesiyle
 *   `/system` / `/vendor` bölümlerinin `rw` bağlanması denetlenir.
 */
@Singleton
class RootDetector @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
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
            "com.topjohnwu.magisk",
            "me.weishu.kernelsu"
        )

        private val IMMUTABLE_SYSTEM_MOUNTS = setOf(
            "/system",
            "/system/bin",
            "/system/xbin",
            "/vendor",
            "/vendor/bin"
        )

        /**
         * `/proc/mounts` satırlarını tam sütun bazlı ayrıştırır.
         * Format: `<device> <mount_point> <fs_type> <options> <dump> <pass>`
         * Böylece `/data/system` veya `tmpfs /etc (rw)` gibi normal Android satırları
         * yanlışlıkla root olarak işaretlenmez.
         */
        internal fun hasWritableSystemMount(procMountsLines: Sequence<String>): Boolean {
            return procMountsLines.any { rawLine ->
                val parts = rawLine.trim().split(Regex("\\s+"))
                if (parts.size < 4) return@any false
                val mountPoint = parts[1]
                val fsType = parts[2]
                val options = parts[3].split(",")

                mountPoint in IMMUTABLE_SYSTEM_MOUNTS &&
                    fsType != "tmpfs" &&
                    options.contains("rw")
            }
        }
    }

    fun detectRoot(): RootStatus {
        val threats = mutableListOf<String>()

        if (checkSuBinaries()) threats.add("SU binary dosyası bulundu")
        if (checkDangerousPackages()) threats.add("Root yönetim uygulaması yüklü")
        if (checkBuildTags()) threats.add("Test-keys sistem yazılımı tespit edildi")
        if (checkRWSystemMounts()) threats.add("Sistem bölümü yazılabilir (rw) durumda")

        return RootStatus(
            isRooted = threats.isNotEmpty(),
            threats = threats
        )
    }

    fun isDebugBuild(): Boolean {
        return try {
            val appInfo = context.packageManager.getApplicationInfo(context.packageName, 0)
            (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        } catch (e: Exception) {
            false
        }
    }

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
                val file = File(path)
                file.exists() && file.isFile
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

    private fun checkRWSystemMounts(): Boolean {
        return try {
            val mountsFile = File("/proc/mounts")
            if (!mountsFile.canRead()) return false
            mountsFile.useLines { lines -> hasWritableSystemMount(lines) }
        } catch (e: Exception) {
            false
        }
    }
}

data class RootStatus(
    val isRooted: Boolean,
    val threats: List<String>
)
