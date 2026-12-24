package com.example.announce

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat

/**
 * Android calls this whenever a notification arrives, once notification access is on.
 * It's idle in between: no polling, wake locks or timers.
 */
class AnnounceService : NotificationListenerService() {
    private lateinit var announcer: Announcer
    private lateinit var audio: AudioManager
    private lateinit var power: PowerManager
    private lateinit var keyguard: KeyguardManager
    private val lastSaid = HashMap<String, Long>()
    private val appNames = HashMap<String, String>()

    /** Headphones unplugged or disconnected: stop talking immediately. */
    private val headphonesGone = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = announcer.stop()
    }

    /** Paused from the app or the Quick Settings tile: stop mid-sentence. */
    private val onPaused = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == Prefs.ENABLED && !Prefs.enabled(this)) announcer.stop()
    }

    override fun onCreate() {
        super.onCreate()
        announcer = Announcer(this)
        audio = getSystemService(AudioManager::class.java)
        power = getSystemService(PowerManager::class.java)
        keyguard = getSystemService(KeyguardManager::class.java)
        ContextCompat.registerReceiver(
            this, headphonesGone, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        Prefs.of(this).registerOnSharedPreferenceChangeListener(onPaused)
    }

    override fun onListenerDisconnected() = announcer.shutdown()

    override fun onDestroy() {
        Prefs.of(this).unregisterOnSharedPreferenceChangeListener(onPaused)
        unregisterReceiver(headphonesGone)
        announcer.shutdown()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, rankingMap: RankingMap) {
        // Cheapest checks first: most notifications stop here.
        if (!Prefs.enabled(this) || sbn.packageName !in Prefs.apps(this)) return
        if (sbn.isOngoing || sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (isSilenced(sbn, rankingMap) || !isGoodMoment()) return

        val text = Formatter.build(appName(sbn.packageName), sbn.notification, Prefs.readMode(this)) ?: return
        if (isRepeat("${sbn.packageName}|$text")) return
        announcer.speak(text, delayMs = Prefs.delayMs(this).toLong())
    }

    /** Silent notifications, and ones Do Not Disturb would hide. */
    private fun isSilenced(sbn: StatusBarNotification, rankingMap: RankingMap): Boolean {
        val ranking = Ranking()
        if (!rankingMap.getRanking(sbn.key, ranking)) return false
        return ranking.importance < NotificationManager.IMPORTANCE_DEFAULT ||
            (Prefs.respectDnd(this) && !ranking.matchesInterruptionFilter())
    }

    /** Not on a call, and the headphone and lock screen options allow it. */
    private fun isGoodMoment(): Boolean = when {
        audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION -> false
        Prefs.headphonesOnly(this) && !headphonesConnected() -> false
        Prefs.onlyWhenLocked(this) && power.isInteractive && !keyguard.isKeyguardLocked -> false
        else -> true
    }

    private fun headphonesConnected() =
        audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONES }

    /** Apps often re-post the same notification, so only say it once. */
    private fun isRepeat(key: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        lastSaid.values.removeAll { now - it >= REPEAT_MS }
        return lastSaid.put(key, now) != null
    }

    private fun appName(pkg: String) = appNames.getOrPut(pkg) {
        runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)
    }

    private companion object {
        const val REPEAT_MS = 120_000L
        @SuppressLint("InlinedApi") // BLE headsets are never reported before Android 12
        val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
        )
    }
}
