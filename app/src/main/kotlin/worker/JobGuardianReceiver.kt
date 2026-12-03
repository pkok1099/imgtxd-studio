package com.onlasdan.studio.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.util.Log
import com.onlasdan.studio.util.InternalIntentGuard
import com.onlasdan.studio.worker.engine.CheckpointManager
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Watchdog Guardian Receiver yang bertugas menjaga ketahanan operasi latar belakang:
 * 1. Memulihkan pekerjaan setelah perangkat dinyalakan kembali (BOOT_COMPLETED).
 * 2. Menghidupkan kembali WorkerService secara instan saat siklus onTimeout FGS selesai.
 * 3. Menjalankan watchdog berkala via AlarmManager untuk memastikan tidak ada pekerjaan terhenti.
 */
class JobGuardianReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "JobGuardianReceiver"
        private const val WATCHDOG_REQUEST_CODE = com.onlasdan.studio.Constants.RequestCode.WATCHDOG_ALARM
        private const val RESUME_REQUEST_CODE = com.onlasdan.studio.Constants.RequestCode.RESUME_ALARM

        /**
         * Menjadwalkan auto-resume instan (default 3 detik) setelah onTimeout terjadi.
         */
        fun scheduleImmediateResume(context: Context, delayMs: Long = 3000L, targetPath: String? = null) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(context, JobGuardianReceiver::class.java).apply {
                    action = WorkerContracts.ACTION_RESUME_INTERRUPTED_JOBS
                    // Eksplisit + package sendiri + token privat: onReceive
                    // menolak custom action tanpa token ini (receiver memang
                    // exported agar BOOT_COMPLETED selalu terkirim oleh sistem).
                    setPackage(context.packageName)
                    if (targetPath != null) {
                        putExtra(WorkerContracts.PREF_KEY_ACTIVE_TARGET_PATH, targetPath)
                    }
                }
                InternalIntentGuard.attach(context, intent)

                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    RESUME_REQUEST_CODE,
                    intent,
                    flags
                )

                val triggerAt = SystemClock.elapsedRealtime() + delayMs
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    // Android 12+: exact alarm hanya bila izinnya aktif
                    // (SCHEDULE_EXACT_ALARM bisa dicabut user); bila tidak,
                    // jatuh ke setAndAllowWhileIdle — resume tetap jalan,
                    // hanya kurang presisi.
                    val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                        alarmManager.canScheduleExactAlarms()
                    if (exactAllowed) {
                        alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            triggerAt,
                            pendingIntent
                        )
                    } else {
                        alarmManager.setAndAllowWhileIdle(
                            AlarmManager.ELAPSED_REALTIME_WAKEUP,
                            triggerAt,
                            pendingIntent
                        )
                    }
                } else {
                    alarmManager.set(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
                Log.d(TAG, "Menjadwalkan auto-resume dalam ${delayMs}ms")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule auto-resume", e)
            }
        }

        /**
         * Menjadwalkan ping watchdog berkala (default 15 menit) saat operasi aktif berjalan.
         */
        fun scheduleWatchdog(context: Context, intervalMs: Long = 15 * 60 * 1000L) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(context, JobGuardianReceiver::class.java).apply {
                    action = WorkerContracts.ACTION_WATCHDOG_PING
                    setPackage(context.packageName)
                }
                InternalIntentGuard.attach(context, intent)

                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }

                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    WATCHDOG_REQUEST_CODE,
                    intent,
                    flags
                )

                val triggerAt = SystemClock.elapsedRealtime() + intervalMs
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                } else {
                    alarmManager.set(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to schedule watchdog alarm", e)
            }
        }

        /**
         * Membatalkan alarm watchdog ketika semua pekerjaan telah selesai.
         */
        fun cancelWatchdog(context: Context) {
            try {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(context, JobGuardianReceiver::class.java).apply {
                    action = WorkerContracts.ACTION_WATCHDOG_PING
                    setPackage(context.packageName)
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                } else {
                    PendingIntent.FLAG_NO_CREATE
                }
                val pendingIntent = PendingIntent.getBroadcast(context, WATCHDOG_REQUEST_CODE, intent, flags)
                if (pendingIntent != null) {
                    alarmManager.cancel(pendingIntent)
                    pendingIntent.cancel()
                }
            } catch (_: Exception) {}
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        Log.d(TAG, "Menerima aksi guardian: $action")

        // Custom action hanya sah dari aplikasi ini sendiri. Receiver exported
        // karena BOOT_COMPLETED butuh akses sistem; tanpa filter intent untuk
        // custom action, app lain masih bisa mengirimnya ke receiver ini via
        // sendBroadcast(setPackage(...)). Karena itu setiap custom action harus
        // membawa token privat InternalIntentGuard yang hanya ditanam oleh
        // PendingIntent milik aplikasi ini; DataStore privat tidak bisa dibaca
        // app lain, jadi token tidak bisa dipalsukan.
        //
        // Catatan: BroadcastReceiver.getSendingPackage() ditandai
        // @SystemApi(MODULE_LIBRARIES) di SDK publik sehingga tidak bisa
        // dipanggil dari app biasa. getSentFromUid() tersedia sebagai API
        // publik sejak API 34 dan dipakai sebagai lapisan tambahan di sana.
        val isCustomAction = action == WorkerContracts.ACTION_RESUME_INTERRUPTED_JOBS ||
            action == WorkerContracts.ACTION_WATCHDOG_PING
        if (isCustomAction && !isTrustedSender(context, intent)) {
            Log.w(TAG, "Menolak $action tanpa token internal yang sah")
            return
        }

        // BOOT_COMPLETED/MY_PACKAGE_REPLACED adalah broadcast sistem yang
        // dilindungi, jadi keduanya tidak membawa token; targetPath yang kosong
        // di sana memang berarti "pakai target aktif yang tersimpan". Untuk
        // custom action, hint yang kosong kini hanya mungkin berasal dari
        // PendingIntent aplikasi ini karena gerbang token di atas sudah lolos.
        val targetHint = when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            WorkerContracts.ACTION_RESUME_INTERRUPTED_JOBS ->
                intent.getStringExtra(WorkerContracts.PREF_KEY_ACTIVE_TARGET_PATH)
            WorkerContracts.ACTION_WATCHDOG_PING -> null
            else -> return
        }

        // goAsync(): pekerjaan async (DataStore IO + cek checkpoint) harus
        // selesai sebelum proses boleh dibunuh sistem. Tanpa goAsync,
        // coroutine di bawah bisa mati bersama proses setelah onReceive
        // selesai sehingga auto-resume kadang tidak pernah jalan.
        //
        // Catatan: sebelumnya checkAndTriggerResume membuat CoroutineScope
        // baru dan fire-and-forget, sehingga pendingResult.finish() sering
        // dipanggil sebelum DataStore read selesai — kemudian proses dibunuh
        // dan resume tidak pernah jalan. Sekarang checkAndTriggerResume
        // adalah suspend fun yang inline ke outer coroutine ini.
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                checkAndTriggerResume(context.applicationContext, targetHint)
            } catch (e: Exception) {
                Log.e(TAG, "Error while checking jobs to resume", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun isTrustedSender(context: Context, intent: Intent): Boolean {
        if (!InternalIntentGuard.isTrusted(context, intent)) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return try {
                // Alarm/PendingIntent milik app ini dikirim dengan uid kita
                // sendiri; sistem tidak mengekspos uid pengirim sebelum API 34.
                // SYSTEM_UID ditoleransi karena AlarmManager dapat melaporkan
                // pengiriman broadcast sebagai sistem; aplikasi lain tidak
                // mungkin memakai uid itu.
                val senderUid = getSentFromUid()
                senderUid == Process.myUid() || senderUid == Process.SYSTEM_UID
            } catch (e: Exception) {
                Log.w(TAG, "Tidak bisa membaca uid pengirim broadcast", e)
                false
            }
        }
        return true
    }

    private suspend fun checkAndTriggerResume(context: Context, targetPathHint: String?) {
        try {
            var targetPath = targetPathHint
            if (targetPath.isNullOrEmpty()) {
                targetPath = context.workerDataStore.data.map { prefs ->
                    prefs[stringPreferencesKey(WorkerContracts.PREF_KEY_ACTIVE_TARGET_PATH)]
                }.first()
            } else {
                // Cross-check: hint dari broadcast extra harus cocok dengan
                // target aktif di workerDataStore. Pada custom action hint ini
                // datang dari PendingIntent aplikasi sendiri (sudah lolos token
                // di onReceive), sehingga perbandingan ini menutup sisa kasus:
                // alarm lama yang masih membawa path yang sudah tidak aktif.
                val stored = context.workerDataStore.data.map { prefs ->
                    prefs[stringPreferencesKey(WorkerContracts.PREF_KEY_ACTIVE_TARGET_PATH)]
                }.first()
                if (stored.isNullOrEmpty() || stored != targetPath) {
                    Log.w(TAG, "targetPathHint '$targetPath' does not match workerDataStore; ignoring")
                    return
                }
            }

            if (!targetPath.isNullOrEmpty()) {
                val hasIncomplete = CheckpointManager.hasIncompleteCheckpoint(targetPath)
                if (hasIncomplete) {
                    Log.i(TAG, "Active job detected for: $targetPath. Waking WorkerService...")
                    val serviceIntent = Intent(context, WorkerService::class.java).apply {
                        this.action = WorkerContracts.ACTION_RESUME_INTERRUPTED_JOBS
                        setPackage(context.packageName)
                        putExtra(WorkerContracts.PREF_KEY_ACTIVE_TARGET_PATH, targetPath)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        context.startForegroundService(serviceIntent)
                    } else {
                        context.startService(serviceIntent)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error while checking jobs to resume", e)
        }
    }
}
