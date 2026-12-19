package com.example

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Tiny in-memory flight recorder (last 80 events, no files, no extra work). Shown in the app under
 * Diagnostics so a miss or a late start can be read afterwards, with times.
 */
object EventLog {
    private const val MAX = 80
    private val times = ArrayDeque<Long>()
    private val texts = ArrayDeque<String>()
    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    @Synchronized
    fun add(text: String) {
        if (texts.size >= MAX) {
            times.removeFirst()
            texts.removeFirst()
        }
        times.addLast(SystemClock.uptimeMillis())
        texts.addLast(text)
        _revision.value = _revision.value + 1L
    }

    @Synchronized
    fun clear() {
        times.clear()
        texts.clear()
        _revision.value = _revision.value + 1L
    }

    @Synchronized
    fun entries(): List<Pair<Long, String>> {
        val now = SystemClock.uptimeMillis()
        val list = ArrayList<Pair<Long, String>>(texts.size)
        for (i in texts.indices) {
            list.add((now - times[i]) to texts[i])
        }
        return list
    }

    /** Newest last, each line with how long ago it happened. */
    @Synchronized
    fun dump(): String {
        val now = SystemClock.uptimeMillis()
        val sb = StringBuilder()
        for (i in texts.indices) {
            sb.append(String.format(Locale.US, "%7d ms ago  %s\n", now - times[i], texts[i]))
        }
        return sb.toString()
    }
}
