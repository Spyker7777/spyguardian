package com.spyguardian.app

import android.app.usage.UsageStatsManager
import android.content.Context
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.*

class UsageReportWorker(appContext: Context, params: WorkerParameters) :
    CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val usageManager = applicationContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val end = System.currentTimeMillis()
            val start = end - (15 * 60 * 1000)

            val stats = usageManager.queryUsageStats(UsageStatsManager.INTERVAL_BEST, start, end)
            if (stats.isNullOrEmpty()) return Result.success()

            val deviceId = Settings.Secure.getString(
                applicationContext.contentResolver, Settings.Secure.ANDROID_ID
            )
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

            val db = FirebaseDatabase.getInstance().reference
            val usageMap = mutableMapOf<String, Any>()

            for (usage in stats) {
                if (usage.totalTimeInForeground > 0) {
                    val key = usage.packageName.replace(".", "_")
                    usageMap["$key/totalMs"] = usage.totalTimeInForeground
                    usageMap["$key/lastUsed"] = usage.lastTimeUsed
                }
            }

            if (usageMap.isNotEmpty()) {
                db.child("devices").child(deviceId).child("usage").child(today).updateChildren(usageMap)
                db.child("devices").child(deviceId).child("lastSeen").setValue(end)
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
    }
