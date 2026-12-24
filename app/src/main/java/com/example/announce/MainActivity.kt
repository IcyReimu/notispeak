package com.example.announce

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import java.util.Locale

/** The settings screen. */
class MainActivity : ComponentActivity() {
    private class AppItem(val pkg: String, val name: String, val icon: ImageBitmap?)
    private class VoiceItem(val name: String, val label: String)
    private enum class OpenDialog { ACCESS, VOICE, READ_MODE }

    private lateinit var announcer: Announcer
    private lateinit var listener: ComponentName
    private var askedForAccess = false

    private var granted by mutableStateOf(true)
    private var enabled by mutableStateOf(true)
    private var headphonesOnly by mutableStateOf(true)
    private var onlyWhenLocked by mutableStateOf(false)
    private var respectDnd by mutableStateOf(true)
    private var readMode by mutableStateOf(ReadMode.SENTENCE)
    private var rate by mutableFloatStateOf(1f)
    private var pitch by mutableFloatStateOf(1f)
    private var delayMs by mutableFloatStateOf(0f)

    private var voices by mutableStateOf<List<VoiceItem>>(emptyList())
    private var voiceName by mutableStateOf("")

    private var recommended by mutableStateOf<List<AppItem>?>(null) // null while loading
    private var otherApps by mutableStateOf<List<AppItem>>(emptyList())
    private var selected by mutableStateOf<Set<String>>(emptySet())
    private var query by mutableStateOf("")
    private var showRecommended by mutableStateOf(true)
    private var showAll by mutableStateOf(false)
    private var dialog by mutableStateOf<OpenDialog?>(null)

    // ---------- lifecycle ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        listener = ComponentName(this, AnnounceService::class.java)
        announcer = Announcer(this).also { it.onReady = ::loadVoices }

        headphonesOnly = Prefs.headphonesOnly(this)
        onlyWhenLocked = Prefs.onlyWhenLocked(this)
        respectDnd = Prefs.respectDnd(this)
        readMode = Prefs.readMode(this)
        rate = Prefs.rate(this)
        pitch = Prefs.pitch(this)
        delayMs = Prefs.delayMs(this)
        selected = Prefs.apps(this)

        loadApps()
        setContent { AppTheme { Screen() } }
    }

    override fun onStart() {
        super.onStart()
        announcer.load() // also picks up voices downloaded while we were away
    }

    override fun onResume() {
        super.onResume()
        enabled = Prefs.enabled(this) // may have changed from the Quick Settings tile
        granted = getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(listener)
        if (granted) {
            NotificationListenerService.requestRebind(listener)
            if (dialog == OpenDialog.ACCESS) dialog = null
        } else if (!askedForAccess) {
            askedForAccess = true
            dialog = OpenDialog.ACCESS
        }
    }

    override fun onStop() {
        announcer.shutdown() // don't keep the speech engine loaded in the background
        super.onStop()
    }

    // ---------- data ----------

    private fun loadApps() {
        val chosen = selected
        val iconPx = (32 * resources.displayMetrics.density).toInt()
        Thread {
            val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val (first, rest) = packageManager.queryIntentActivities(launcher, 0)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName != packageName }
                .map {
                    val icon = runCatching {
                        it.loadIcon(packageManager).toBitmap(iconPx, iconPx).asImageBitmap()
                    }.getOrNull()
                    AppItem(it.activityInfo.packageName, it.loadLabel(packageManager).toString(), icon)
                }
                .sortedWith(compareBy({ it.pkg !in chosen }, { it.name.lowercase() }))
                .partition { it.pkg in chosen || it.pkg in RECOMMENDED_APPS }
            runOnUiThread { recommended = first; otherApps = rest }
        }.start()
    }

    private fun loadVoices() {
        val language = Locale.getDefault().language
        val perPlace = HashMap<String, Int>()
        voices = announcer.offlineVoices()
            .sortedWith(
                compareBy<Voice>(
                    { it.locale.language != language }, { it.locale.displayName }, { -it.quality }, { it.name },
                )
            )
            .map {
                val place = it.locale.displayName
                val number = (perPlace[place] ?: 0) + 1
                perPlace[place] = number
                val quality = if (it.quality >= Voice.QUALITY_HIGH) " · HQ" else ""
                VoiceItem(it.name, "$place · Voice $number$quality")
            }
        voiceName = Prefs.voice(this).ifEmpty { announcer.currentVoiceName().orEmpty() }
    }

    // ---------- actions ----------

    private fun preview() = announcer.speakNow("From Alex on Discord. Hello! How's it going?")

    private fun setAnnouncing(on: Boolean) {
        enabled = on
        Prefs.set(this, Prefs.ENABLED, on)
    }

    private fun toggleApp(pkg: String) {
        selected = if (pkg in selected) selected - pkg else selected + pkg
        Prefs.setApps(this, selected)
    }

    /** Opens this app's own notification access switch, or the full list on older phones. */
    private fun openAccessSettings() {
        val direct = Build.VERSION.SDK_INT >= 30 && tryStart(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener.flattenToString())
        )
        if (!direct && !tryStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) showCouldntOpen()
    }

    private fun openAppInfo() {
        val uri = Uri.fromParts("package", packageName, null)
        if (!tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))) showCouldntOpen()
    }

    private fun openVoiceDownloads() {
        val opened = tryStart(Intent("com.android.settings.TTS_SETTINGS")) ||
            tryStart(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        if (!opened) showCouldntOpen()
    }

    private fun tryStart(intent: Intent) = runCatching { startActivity(intent) }.isSuccess

    private fun showCouldntOpen() =
        Toast.makeText(this, "Couldn't open that settings page", Toast.LENGTH_SHORT).show()

    // ---------- UI ----------

    @Composable
    private fun Screen() {
        Scaffold(containerColor = MaterialTheme.colorScheme.surface) { insets ->
            LazyColumn(
                Modifier.padding(top = insets.calculateTopPadding()), // keeps the status bar clear when scrolled
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 16.dp, bottom = insets.calculateBottomPadding() + 24.dp,
                ),
            ) {
                item {
                    Text(
                        "NotiSpeak", style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 20.dp),
                    )
                }
                item { if (granted) MainSwitch() else AccessCard() }
                item { VoiceSection() }
                item { OptionsSection() }
                item { SectionLabel("Apps") }
                item { SearchBox() }
                appList()
            }
        }
        when (dialog) {
            OpenDialog.ACCESS -> AccessDialog()
            OpenDialog.VOICE -> VoiceDialog()
            OpenDialog.READ_MODE -> ReadModeDialog()
            null -> Unit
        }
    }

    @Composable
    private fun MainSwitch() {
        val colors = MaterialTheme.colorScheme
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(if (enabled) colors.primaryContainer else colors.surfaceContainerHighest)
                .clickable { setAnnouncing(!enabled) }
                .padding(horizontal = 24.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Use NotiSpeak", style = MaterialTheme.typography.titleMedium,
                color = if (enabled) colors.onPrimaryContainer else colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = enabled, onCheckedChange = ::setAnnouncing)
        }
    }

    @Composable
    private fun AccessCard() {
        val colors = MaterialTheme.colorScheme
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.errorContainer).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Notification access is off", style = MaterialTheme.typography.titleMedium,
                color = colors.onErrorContainer,
            )
            Text(
                "Turn it on so NotiSpeak can read your notifications. If the switch is greyed out, open App info, " +
                    "tap ⋮ → Allow restricted settings, then try again.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = ::openAccessSettings) { Text("Turn on") }
                OutlinedButton(onClick = ::openAppInfo) { Text("App info") }
            }
        }
    }

    @Composable
    private fun VoiceSection() {
        val voiceLabel = voices.firstOrNull { it.name == voiceName }?.label ?: "Phone default"
        val times = { v: Float -> "%.1f×".format(Locale.US, v) }
        Column {
            SectionLabel("Voice")
            ActionTile(0, 5, "Voice", voiceLabel) { if (voices.isNotEmpty()) dialog = OpenDialog.VOICE }
            SliderTile(1, 5, "Speed", null, rate, 0.5f..2f, 14, times) {
                rate = it; Prefs.set(this@MainActivity, Prefs.RATE, it); preview()
            }
            SliderTile(2, 5, "Pitch", null, pitch, 0.5f..2f, 14, times) {
                pitch = it; Prefs.set(this@MainActivity, Prefs.PITCH, it); preview()
            }
            ActionTile(3, 5, "Play a preview", "\"From Alex on Discord. Hello!\"", ::preview)
            ActionTile(4, 5, "Get more voices", "Download voices in your phone's speech settings", ::openVoiceDownloads)
        }
    }

    @Composable
    private fun OptionsSection() {
        Column {
            SectionLabel("When to announce")
            SwitchTile(0, 5, "Only with headphones", "Stay quiet on the phone speaker", headphonesOnly) {
                headphonesOnly = it; Prefs.set(this@MainActivity, Prefs.HEADPHONES_ONLY, it)
            }
            SwitchTile(1, 5, "Only when locked", "Stay quiet while you're using your phone", onlyWhenLocked) {
                onlyWhenLocked = it; Prefs.set(this@MainActivity, Prefs.ONLY_WHEN_LOCKED, it)
            }
            SwitchTile(2, 5, "Respect Do Not Disturb", "Stay quiet when notifications are silenced", respectDnd) {
                respectDnd = it; Prefs.set(this@MainActivity, Prefs.RESPECT_DND, it)
            }
            ActionTile(3, 5, "How much to read", readMode.label) { dialog = OpenDialog.READ_MODE }
            SliderTile(
                4, 5, "Delay before speaking", "Lets the notification sound play first",
                delayMs, 0f..2000f, 39, { "%.2f s".format(Locale.US, it / 1000) },
            ) {
                delayMs = it; Prefs.set(this@MainActivity, Prefs.DELAY_MS, it)
            }
        }
    }

    @Composable
    private fun SearchBox() {
        val fill = MaterialTheme.colorScheme.surfaceContainerHigh
        TextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            placeholder = { Text("Search apps") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = fill, unfocusedContainerColor = fill,
            ),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
    }

    private fun LazyListScope.appList() {
        val first = recommended
        val search = query.trim()
        when {
            first == null -> item { Hint("Loading apps…") }
            search.isNotEmpty() -> {
                val matches = (first + otherApps).filter { it.name.contains(search, ignoreCase = true) }
                if (matches.isEmpty()) item { Hint("No apps found") }
                appTiles(matches)
            }
            else -> {
                item { GroupHeader("Recommended", first.size, showRecommended) { showRecommended = !showRecommended } }
                if (showRecommended) {
                    if (first.isEmpty()) item { Hint("No common chat apps found. Check All apps.") }
                    appTiles(first)
                }
                item { GroupHeader("All apps", otherApps.size, showAll) { showAll = !showAll } }
                if (showAll) appTiles(otherApps)
            }
        }
    }

    private fun LazyListScope.appTiles(apps: List<AppItem>) =
        itemsIndexed(apps, key = { _, app -> app.pkg }) { index, app -> AppTile(app, index, apps.size) }

    @Composable
    private fun AppTile(app: AppItem, index: Int, count: Int) {
        Row(
            Modifier.tile(index, count).clickable { toggleApp(app.pkg) }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (app.icon != null) Image(app.icon, contentDescription = null, modifier = Modifier.size(32.dp))
            else Spacer(Modifier.size(32.dp))
            Text(
                app.name, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            )
            Switch(checked = app.pkg in selected, onCheckedChange = { toggleApp(app.pkg) })
        }
    }

    @Composable
    private fun Hint(text: String) =
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(20.dp))

    @Composable
    private fun AccessDialog() {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Allow notification access") },
            text = {
                Text("NotiSpeak needs notification access to read your notifications aloud. Everything stays on your phone.")
            },
            confirmButton = {
                TextButton(onClick = { dialog = null; openAccessSettings() }) { Text("Open settings") }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Not now") } },
        )
    }

    @Composable
    private fun VoiceDialog() {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Voice") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(voices, key = { it.name }) {
                        RadioRow(it.label, null, selected = it.name == voiceName) {
                            voiceName = it.name
                            Prefs.set(this@MainActivity, Prefs.VOICE, it.name)
                            preview()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Done") } },
        )
    }

    @Composable
    private fun ReadModeDialog() {
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("How much to read") },
            text = {
                Column {
                    ReadMode.entries.forEach {
                        RadioRow(it.label, it.summary, selected = it == readMode) {
                            readMode = it
                            Prefs.set(this@MainActivity, Prefs.READ_MODE, it.key)
                            dialog = null
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
    }
}
