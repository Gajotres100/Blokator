package hr.blokator

import java.util.Calendar

/** Ista pravila kao u ekstenziji (common.js). */
object Rules {
    private val SCHEME = Regex("^[a-z][a-z0-9+.-]*://")
    private val HOST = Regex("^([a-z0-9-]+\\.)+[a-z0-9-]+$")

    /** "https://www.Reddit.com/r/all/" -> "reddit.com/r/all"; neispravno -> "" */
    fun normalize(input: String): String {
        var s = input.trim().lowercase().replace(SCHEME, "").removePrefix("*.").removePrefix("www.")
        s = s.substringBefore('#').trimEnd('/')
        val i = s.indexOf('/')
        val host = (if (i == -1) s else s.substring(0, i)).replace(Regex(":\\d+$"), "")
        val path = if (i == -1) "" else s.substring(i)
        return if (HOST.matches(host)) host + path else ""
    }

    /** Odgovara li tekst iz adresne trake ("reddit.com/r/x", "https://old.reddit.com") unosu? */
    fun matches(entry: String, urlText: String): Boolean {
        val u = urlText.trim().lowercase()
        if (u.isEmpty() || u.contains(' ')) return false
        val noScheme = u.replace(SCHEME, "")
        val cut = noScheme.indexOfFirst { it == '/' || it == '?' || it == '#' }
        val host = (if (cut == -1) noScheme else noScheme.substring(0, cut))
            .substringAfter('@').substringBefore(':')
        val rest = if (cut == -1) "" else noScheme.substring(cut)
        val eHost = entry.substringBefore('/')
        val ePath = if ('/' in entry) entry.substring(entry.indexOf('/')) else ""
        if (host != eHost && !host.endsWith(".$eHost")) return false
        return ePath.isEmpty() || rest.startsWith(ePath)
    }

    /** days: 0 = nedjelja … 6 = subota (kao JS getDay()). */
    fun scheduleActive(enabled: Boolean, days: Set<Int>, start: String, end: String, cal: Calendar): Boolean {
        if (!enabled) return true
        fun toMin(t: String) = t.split(":").let { (it[0].toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) }
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val day = cal.get(Calendar.DAY_OF_WEEK) - 1
        val s = toMin(start)
        val e = toMin(end)
        return when {
            s == e -> day in days
            s < e -> day in days && now >= s && now < e
            now >= s -> day in days                    // preko ponoći, prvi dio
            else -> ((day + 6) % 7) in days && now < e // preko ponoći, nakon ponoći
        }
    }

    fun fmtDuration(ms: Long): String {
        val m = maxOf(0L, (ms + 59_999) / 60_000)
        if (m < 60) return "$m min"
        val h = m / 60
        return if (h < 48) "$h h ${m % 60} min" else "${h / 24} d ${h % 24} h"
    }
}
