package com.example.domain.telemetry

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.SystemClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DeviceTelemetry(
    val formattedTime: String = "",
    val formattedDate: String = "",
    val todayDateKey: String = "",
    val greetingEn: String = "Welcome",
    val greetingBn: String = "স্বাগতম",
    val cpuUsagePercent: Int = 0,
    val deviceTempCelsius: Int? = null,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val ramFraction: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val storageFraction: Float = 0f,
    val batteryPercent: Int = -1,
    val networkOnline: Boolean = false,
    val networkSpeedLabel: String = "0.00 Mbps"
)

class DeviceTelemetryProvider(private val appContext: Context) {

    private var prevProcCpuMs: Long = Process.getElapsedCpuTime()
    private var prevWallMs: Long = SystemClock.elapsedRealtime()
    private var prevTotalCpu: Long = -1L
    private var prevIdleCpu: Long = -1L

    private var prevTrafficBytes: Long = readTotalTrafficBytes()
    private var prevTrafficTimeMs: Long = SystemClock.elapsedRealtime()

    fun observeTelemetry(intervalMs: Long = 1000L): Flow<DeviceTelemetry> = flow {
        while (true) {
            emit(readSnapshot())
            delay(intervalMs)
        }
    }

    fun readSnapshot(): DeviceTelemetry {
        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.US)
        val dateFmt = SimpleDateFormat("MMMM d, yyyy", Locale.US)
        val dateKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val (greetingEn, greetingBn) = when (hour) {
            in 5..11 -> "Good Morning" to "সুপ্রভাত"
            in 12..16 -> "Good Afternoon" to "শুভ অপরাহ্ণ"
            in 17..20 -> "Good Evening" to "শুভ সন্ধ্যা"
            else -> "Good Night" to "শুভ রাত্রি"
        }

        // Real CPU Usage: try /proc/stat first, fallback to Process elapsed CPU time across cores
        val cpuPercent = readRealCpuPercent()

        // Real RAM via ActivityManager
        var ramUsedGb = 0f
        var ramTotalGb = 0f
        var ramFraction = 0f
        try {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            if (am != null) {
                val memInfo = ActivityManager.MemoryInfo()
                am.getMemoryInfo(memInfo)
                val totalBytes = memInfo.totalMem.coerceAtLeast(1L)
                val usedBytes = (totalBytes - memInfo.availMem).coerceAtLeast(0L)
                ramTotalGb = totalBytes / (1024f * 1024f * 1024f)
                ramUsedGb = usedBytes / (1024f * 1024f * 1024f)
                ramFraction = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            }
        } catch (_: Exception) {
        }

        // Real Internal Storage via StatFs
        var storageUsedGb = 0f
        var storageTotalGb = 0f
        var storageFraction = 0f
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.totalBytes.coerceAtLeast(1L)
            val availBytes = stat.availableBytes.coerceAtLeast(0L)
            val usedBytes = (totalBytes - availBytes).coerceAtLeast(0L)
            storageTotalGb = totalBytes / (1024f * 1024f * 1024f)
            storageUsedGb = usedBytes / (1024f * 1024f * 1024f)
            storageFraction = (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } catch (_: Exception) {
        }

        // Real Battery Level & Thermal Temperature Sensor
        var batteryPercent = -1
        var deviceTempCelsius: Int? = null
        try {
            val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            if (level in 0..100) {
                batteryPercent = level
            }
            val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (batteryIntent != null) {
                if (batteryPercent < 0) {
                    val rawLevel = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                    if (rawLevel >= 0) {
                        batteryPercent = ((rawLevel * 100f) / scale).roundToInt().coerceIn(0, 100)
                    }
                }
                val tempTenths = batteryIntent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
                if (tempTenths != Int.MIN_VALUE && tempTenths in -200..1500) {
                    deviceTempCelsius = (tempTenths / 10f).roundToInt()
                }
            }
        } catch (_: Exception) {
        }

        // Real Network connectivity & live TrafficStats throughput
        var networkOnline = false
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNet = cm?.activeNetwork
            val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
            networkOnline = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        } catch (_: Exception) {
        }

        val speedLabel = readNetworkSpeedLabel(networkOnline)

        return DeviceTelemetry(
            formattedTime = timeFmt.format(now),
            formattedDate = dateFmt.format(now),
            todayDateKey = dateKeyFmt.format(now),
            greetingEn = greetingEn,
            greetingBn = greetingBn,
            cpuUsagePercent = cpuPercent,
            deviceTempCelsius = deviceTempCelsius,
            ramUsedGb = ramUsedGb,
            ramTotalGb = ramTotalGb,
            ramFraction = ramFraction,
            storageUsedGb = storageUsedGb,
            storageTotalGb = storageTotalGb,
            storageFraction = storageFraction,
            batteryPercent = batteryPercent,
            networkOnline = networkOnline,
            networkSpeedLabel = speedLabel
        )
    }

    private fun readRealCpuPercent(): Int {
        // Attempt kernel /proc/stat when readable
        try {
            val line = File("/proc/stat").bufferedReader().use { it.readLine() }
            if (line != null && line.startsWith("cpu ")) {
                val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
                if (parts.size >= 4) {
                    val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
                    val total = parts.sum()
                    if (prevTotalCpu >= 0L && total > prevTotalCpu) {
                        val deltaTotal = total - prevTotalCpu
                        val deltaIdle = (idle - prevIdleCpu).coerceAtLeast(0L)
                        prevTotalCpu = total
                        prevIdleCpu = idle
                        return (((deltaTotal - deltaIdle) * 100.0) / deltaTotal).roundToInt().coerceIn(0, 100)
                    }
                    prevTotalCpu = total
                    prevIdleCpu = idle
                }
            }
        } catch (_: Exception) {
            // SELinux restricts /proc/stat on Android 8+; fall back to real process CPU ratio
        }

        val nowCpuMs = Process.getElapsedCpuTime()
        val nowWallMs = SystemClock.elapsedRealtime()
        val deltaWall = (nowWallMs - prevWallMs).coerceAtLeast(1L)
        val deltaCpu = (nowCpuMs - prevProcCpuMs).coerceAtLeast(0L)
        prevProcCpuMs = nowCpuMs
        prevWallMs = nowWallMs

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val rawPercent = ((deltaCpu.toFloat() / (deltaWall.toFloat() * cores)) * 100f)
        return rawPercent.roundToInt().coerceIn(1, 100)
    }

    private fun readTotalTrafficBytes(): Long {
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val safeRx = if (rx == TrafficStats.UNSUPPORTED.toLong()) 0L else rx.coerceAtLeast(0L)
        val safeTx = if (tx == TrafficStats.UNSUPPORTED.toLong()) 0L else tx.coerceAtLeast(0L)
        return safeRx + safeTx
    }

    private fun readNetworkSpeedLabel(online: Boolean): String {
        val nowBytes = readTotalTrafficBytes()
        val nowMs = SystemClock.elapsedRealtime()
        val deltaMs = (nowMs - prevTrafficTimeMs).coerceAtLeast(250L)
        val deltaBytes = (nowBytes - prevTrafficBytes).coerceAtLeast(0L)
        prevTrafficBytes = nowBytes
        prevTrafficTimeMs = nowMs

        if (!online) return "0.00 Mbps"
        val bitsPerSec = (deltaBytes * 8.0 * 1000.0) / deltaMs.toDouble()
        val mbps = bitsPerSec / 1_000_000.0
        return String.format(Locale.US, "%.2f Mbps", mbps)
    }
}
