package hr.blokator

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Sve postavke u SharedPreferences. Unosi su domene ("reddit.com", "youtube.com/shorts")
 * ili aplikacije s prefiksom "app:" ("app:com.reddit.frontpage").
 */
class Store(ctx: Context) {
    private val app = ctx.applicationContext
    private val p: SharedPreferences = app.getSharedPreferences("blokator", Context.MODE_PRIVATE)

    init {
        // Do verzije 1.2 reddit.com je bio zadan i kad popis nikad nije spremljen. Tko nadograđuje
        // zadržava ga, a nova instalacija počinje s praznim popisom i odabirom na početnoj.
        if (!p.contains("sites")) {
            val info = app.packageManager.getPackageInfo(app.packageName, 0)
            val upgraded = p.all.isNotEmpty() || info.firstInstallTime != info.lastUpdateTime
            writeList("sites", if (upgraded) listOf("reddit.com") else emptyList())
        }
    }

    var sites: List<String>
        get() = readList("sites", emptyList())
        set(v) = writeList("sites", v)

    /** Imena paketa blokiranih aplikacija. */
    var apps: List<String>
        get() = readList("apps", emptyList())
        set(v) = writeList("apps", v)

    var waitSeconds by intPref("waitSeconds", 30)
    var maxUnlockMinutes by intPref("maxUnlockMinutes", 10)
    var maxUnlocksPerDay by intPref("maxUnlocksPerDay", 3)
    /**
     * Rečenica za otključavanje. Zadana rečenica (na bilo kojem jeziku) se ne sprema doslovno,
     * nego se uvijek prikazuje na trenutnom jeziku aplikacije. Spremaju se samo vlastite rečenice.
     */
    var phrase: String
        get() = p.getString("phrase", null)?.takeUnless { it in defaultPhrases() }
            ?: app.getString(R.string.default_phrase)
        set(v) {
            if (v in defaultPhrases()) p.edit().remove("phrase").apply()
            else p.edit().putString("phrase", v).apply()
        }

    private fun defaultPhrases(): Set<String> = listOf("en", "hr").map { tag ->
        val cfg = android.content.res.Configuration(app.resources.configuration)
        cfg.setLocale(Locale.forLanguageTag(tag))
        app.createConfigurationContext(cfg).getString(R.string.default_phrase)
    }.toSet()
    var schedEnabled by boolPref("schedEnabled", false)
    var schedStart by stringPref("schedStart", "08:00")
    var schedEnd by stringPref("schedEnd", "17:00")
    var blockOtherBrowsers by boolPref("blockOtherBrowsers", false)
    /** Je li blokiranje ikad bilo uključeno (za poruku na početnoj). */
    var wasOn by boolPref("wasOn", false)
    var lockUntil by longPref("lockUntil", 0L)

    var schedDays: Set<Int>
        get() = p.getString("schedDays", "1,2,3,4,5")!!.split(',').mapNotNull { it.toIntOrNull() }.toSet()
        set(v) = p.edit().putString("schedDays", v.sorted().joinToString(",")).apply()

    fun isLocked() = lockUntil > System.currentTimeMillis()

    fun scheduleActive(cal: Calendar = Calendar.getInstance()) =
        Rules.scheduleActive(schedEnabled, schedDays, schedStart, schedEnd, cal)

    // ---- otključavanja ----

    fun activeUnlocks(now: Long = System.currentTimeMillis()): Map<String, Long> {
        val o = JSONObject(p.getString("unlocks", "{}")!!)
        return o.keys().asSequence().associateWith { o.getLong(it) }.filterValues { it > now }
    }

    private fun saveUnlocks(m: Map<String, Long>) =
        p.edit().putString("unlocks", JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }.toString()).apply()

    fun removeUnlock(entry: String) = saveUnlocks(activeUnlocks() - entry)
    fun clearUnlocks() = saveUnlocks(emptyMap())

    fun unlocksToday(): Int = if (p.getString("unlockDay", "") == today()) p.getInt("unlockN", 0) else 0

    /** Vraća poruku o grešci ili null ako je otključano. */
    fun tryUnlock(entry: String, minutes: Int): String? {
        if (isLocked()) return app.getString(R.string.err_strict)
        val used = unlocksToday()
        if (used >= maxUnlocksPerDay) return app.getString(R.string.err_no_unlocks)
        val m = minutes.coerceIn(1, maxOf(1, maxUnlockMinutes))
        saveUnlocks(activeUnlocks() + (entry to System.currentTimeMillis() + m * 60_000L))
        p.edit().putString("unlockDay", today()).putInt("unlockN", used + 1).apply()
        return null
    }

    // ---- što je trenutno blokirano ----

    fun blockedSites(): List<String> {
        if (!scheduleActive()) return emptyList()
        val u = activeUnlocks()
        return sites.filter { it !in u }
    }

    fun isAppBlocked(pkg: String): Boolean =
        pkg in apps && scheduleActive() && "app:$pkg" !in activeUnlocks()

    // ---- statistika ----

    fun recordBlock(entry: String) {
        val s = stats()
        val d = today()
        val day = s.optJSONObject(d) ?: JSONObject().also { s.put(d, it) }
        day.put(entry, day.optInt(entry) + 1)
        val cutoff = today(System.currentTimeMillis() - 60L * 86_400_000)
        s.keys().asSequence().toList().filter { it < cutoff }.forEach { s.remove(it) }
        p.edit().putString("stats", s.toString()).apply()
    }

    fun stats(): JSONObject = JSONObject(p.getString("stats", "{}")!!)

    fun blocksOn(day: String, entry: String): Int = stats().optJSONObject(day)?.optInt(entry) ?: 0

    // ---- pomoćno ----

    private fun readList(key: String, def: List<String>): List<String> {
        val raw = p.getString(key, null) ?: return def
        val a = JSONArray(raw)
        return List(a.length()) { a.getString(it) }
    }

    private fun writeList(key: String, v: List<String>) =
        p.edit().putString(key, JSONArray(v.distinct()).toString()).apply()

    private fun intPref(key: String, def: Int) = pref(key, { getInt(key, def) }, { putInt(key, it) })
    private fun longPref(key: String, def: Long) = pref(key, { getLong(key, def) }, { putLong(key, it) })
    private fun boolPref(key: String, def: Boolean) = pref(key, { getBoolean(key, def) }, { putBoolean(key, it) })
    private fun stringPref(key: String, def: String) = pref(key, { getString(key, def)!! }, { putString(key, it) })

    private fun <T> pref(
        @Suppress("UNUSED_PARAMETER") key: String,
        get: SharedPreferences.() -> T,
        put: SharedPreferences.Editor.(T) -> Unit,
    ) = object : ReadWriteProperty<Any?, T> {
        override fun getValue(thisRef: Any?, property: KProperty<*>): T = p.get()
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) = p.edit().apply { put(value) }.apply()
    }

    companion object {
        fun today(ms: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(ms))
    }
}
