package com.example.announce

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Person
import android.os.Build
import android.os.Bundle

/** How much of a notification to read out. [key] is what's stored in settings. */
enum class ReadMode(val key: String, val label: String, val summary: String) {
    SENDER("off", "Just who it's from", "\"From Alex on Discord\""),
    SENTENCE("sentence", "First sentence", "Stops at the first full stop"),
    LINE("line", "First line", "Stops at the first line break"),
    FULL("full", "Whole message", "Up to about 300 characters");

    companion object {
        fun of(key: String?) = entries.firstOrNull { it.key == key } ?: SENTENCE
    }
}

/**
 * Turns a notification into what gets spoken:
 *  - chat message:  "From Alex on Discord. Hello"
 *  - group chat:    "From Alex in Book club on WhatsApp. Hello"
 *  - anything else: "From Calendar. Dentist at 3 pm"
 */
object Formatter {
    private const val MAX_FULL = 300
    private const val MAX_SHORT = 160
    private val link = Regex("""https?://\S+|www\.\S+""")
    private val spaces = Regex("""\s+""")
    private val sentenceEnd = Regex("""(?<=[.!?…])\s+""")

    /** Returns null when there's nothing worth saying, such as a message you sent yourself. */
    @SuppressLint("InlinedApi") // the group flag is simply absent before Android 9
    fun build(app: String, n: Notification, mode: ReadMode): String? {
        val extras = n.extras
        val title = extras.text(Notification.EXTRA_TITLE)
        val short = extras.text(Notification.EXTRA_TEXT)
        val expanded = extras.text(Notification.EXTRA_BIG_TEXT)
        val body = if (mode == ReadMode.FULL) expanded.ifEmpty { short } else short.ifEmpty { expanded }
        val message = latestMessage(extras)

        val from: String
        val content: String
        when {
            message != null -> {
                val (sender, text) = message
                if (sender.isNullOrBlank()) return null
                val chat = extras.text(Notification.EXTRA_CONVERSATION_TITLE).trimStart('#').trim()
                val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) &&
                    chat.isNotEmpty() && !chat.equals(sender, ignoreCase = true)
                from = if (isGroup) "From $sender in $chat on $app" else "From $sender on $app"
                content = text
            }
            n.category == Notification.CATEGORY_MESSAGE && title.isNotEmpty() && !title.equals(app, true) -> {
                from = "From $title on $app"
                content = body
            }
            title.isEmpty() && body.isEmpty() -> return null
            else -> {
                from = "From $app"
                content = listOf(title, body)
                    .filter { it.isNotEmpty() && !it.equals(app, ignoreCase = true) }
                    .distinct()
                    .joinToString(". ")
            }
        }

        val excerpt = excerpt(content, mode)
        return if (excerpt.isEmpty()) from else "$from. $excerpt"
    }

    /** "From Alex…" becomes "And from Alex…" when it follows another announcement. */
    fun joined(text: String) = "And " + text.replaceFirstChar(Char::lowercase)

    /** The part of [content] to read: links replaced, whitespace tidied, cut to [mode]'s length. */
    fun excerpt(content: String, mode: ReadMode): String {
        if (mode == ReadMode.SENDER) return ""
        val lines = link.replace(content, "a link").lines()
            .map { spaces.replace(it, " ").trim() }
            .filter { it.isNotEmpty() }
        val text = when (mode) {
            ReadMode.FULL -> lines.joinToString(" ")
            ReadMode.LINE -> lines.firstOrNull().orEmpty()
            else -> sentenceEnd.split(lines.firstOrNull().orEmpty(), 2).first()
        }
        val max = if (mode == ReadMode.FULL) MAX_FULL else MAX_SHORT
        if (text.length <= max) return text
        val lastSpace = text.lastIndexOf(' ', max)
        return text.substring(0, if (lastSpace > max / 2) lastSpace else max)
    }

    /** Sender and text of the newest message in a chat notification. No sender means you sent it. */
    @Suppress("DEPRECATION")
    private fun latestMessage(extras: Bundle): Pair<String?, String>? {
        val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.lastOrNull() as? Bundle ?: return null
        val text = last.text("text").ifEmpty { return null }
        val sender = last.getCharSequence("sender")
            ?: if (Build.VERSION.SDK_INT >= 28) last.getParcelable<Person>("sender_person")?.name else null
        return sender?.toString()?.trim() to text
    }

    private fun Bundle.text(key: String) = getCharSequence(key)?.toString()?.trim().orEmpty()
}
