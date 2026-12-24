package com.example.announce

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** Settings, stored on the phone. */
object Prefs {
    const val ENABLED = "enabled"
    const val HEADPHONES_ONLY = "headphonesOnly"
    const val ONLY_WHEN_LOCKED = "onlyWhenLocked"
    const val RESPECT_DND = "respectDnd"
    const val READ_MODE = "readMode"
    const val VOICE = "voiceName"
    const val RATE = "rate"
    const val PITCH = "pitch"
    const val DELAY_MS = "delayMs"
    private const val APPS = "apps"

    fun of(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("announce", Context.MODE_PRIVATE)

    fun enabled(c: Context) = of(c).getBoolean(ENABLED, true)
    fun headphonesOnly(c: Context) = of(c).getBoolean(HEADPHONES_ONLY, true)
    fun onlyWhenLocked(c: Context) = of(c).getBoolean(ONLY_WHEN_LOCKED, false)
    fun respectDnd(c: Context) = of(c).getBoolean(RESPECT_DND, true)
    fun readMode(c: Context) = ReadMode.of(of(c).getString(READ_MODE, null))
    fun voice(c: Context) = of(c).getString(VOICE, null).orEmpty()
    fun rate(c: Context) = of(c).getFloat(RATE, 1f)
    fun pitch(c: Context) = of(c).getFloat(PITCH, 1f)
    fun apps(c: Context): Set<String> = of(c).getStringSet(APPS, null).orEmpty()

    /** How long to wait before speaking, so the notification sound can play first. */
    fun delayMs(c: Context) = of(c).getFloat(DELAY_MS, 300f)

    fun set(c: Context, key: String, value: Boolean) = of(c).edit { putBoolean(key, value) }
    fun set(c: Context, key: String, value: Float) = of(c).edit { putFloat(key, value) }
    fun set(c: Context, key: String, value: String) = of(c).edit { putString(key, value) }
    fun setApps(c: Context, apps: Set<String>) = of(c).edit { putStringSet(APPS, apps) }
}
