package hr.blokator

import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var store: Store
    private lateinit var top: LinearLayout       // status, strogi način, popisi (osvježava se)
    private lateinit var settingsCard: LinearLayout
    private lateinit var bottom: LinearLayout    // statistika

    private val dayNames = listOf("Ned", "Pon", "Uto", "Sri", "Čet", "Pet", "Sub")

    // polja postavki
    private lateinit var waitIn: EditText
    private lateinit var maxMinIn: EditText
    private lateinit var perDayIn: EditText
    private lateinit var phraseIn: EditText
    private lateinit var schedSwitch: Switch
    private lateinit var otherBrowsersSwitch: Switch
    private lateinit var startBtn: Button
    private lateinit var endBtn: Button
    private val dayBoxes = mutableMapOf<Int, CheckBox>()
    private lateinit var saveBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        val root = vbox(16)
        root.label("🛑 Blokator", 26f, bold = true)
        root.label("Zaštita od samog sebe. Unos reddit.com blokira i sve poddomene, a youtube.com/shorts samo taj dio stranice.", 13f, C.MUTED)
            .apply { setPadding(0, dp(4), 0, dp(16)) }
        top = vbox().also { root.addView(it) }
        buildSettings(root)
        bottom = vbox().also { root.addView(it) }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(C.BG)
            addView(root)
            applySystemInsets()
        })
    }

    override fun onResume() {
        super.onResume()
        render()
        fillSettings()
    }

    // ------------------------------------------------------------------ dinamički dio

    private fun render() {
        top.removeAllViews()
        bottom.removeAllViews()
        statusCard()
        lockCard()
        sitesCard()
        appsCard()
        unlocksCard()
        statsCard()
        setSettingsEnabled(!store.isLocked())
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, BlockerService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun statusCard() = top.card {
        if (isServiceEnabled()) {
            label("✅ Blokiranje radi", 16f, C.OK, bold = true)
            if (!store.scheduleActive()) label("Trenutno si izvan rasporeda – blokiranje je pauzirano.", 13f, C.AMBER).gap(4)
        } else {
            label("⚠️ Blokiranje NIJE uključeno", 16f, C.ERROR, bold = true)
            label(
                "1. Otvori Pristupačnost → Instalirane aplikacije → Blokator i uključi ga.\n" +
                    "2. Ako je prekidač siv (Android 13+): Info o aplikaciji → ⋮ (gore desno) → " +
                    "„Dopusti ograničene postavke”, pa ponovi korak 1.", 13f, C.MUTED,
            ).gap(6)
            hbox {
                btn("Pristupačnost", primary = true) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                btn("Info o aplikaciji") {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }.marginStart(8)
            }.gap(10)
        }
    }

    private fun lockCard() {
        if (store.isLocked()) {
            top.card("🔒 Strogi način je uključen") {
                label(
                    "Još ${Rules.fmtDuration(store.lockUntil - System.currentTimeMillis())}. Možeš dodavati stranice i aplikacije, " +
                        "ali ne i micati ih, otključavati ili mijenjati postavke.", 14f,
                )
            }
            return
        }
        top.card("Strogi način") {
            label("Zaključaj se na određeno vrijeme: bez otključavanja, brisanja s popisa i mijenjanja postavki.", 13f, C.MUTED)
            hbox {
                val hours = input("sati", "8", numeric = true)
                hours.layoutParams = LinearLayout.LayoutParams(dp(90), LinearLayout.LayoutParams.WRAP_CONTENT)
                label("sati", 14f).marginStart(8)
                btn("Zaključaj", primary = true) {
                    val h = (hours.text.toString().toIntOrNull() ?: 0).coerceIn(1, 720)
                    confirm("Sljedećih $h h nećeš moći micati stranice, otključavati ih ni mijenjati postavke. Ovo se ne može poništiti.") {
                        store.lockUntil = System.currentTimeMillis() + h * 3_600_000L
                        store.clearUnlocks()
                        render()
                    }
                }.marginStart(12)
            }.gap(10)
        }
    }

    private fun sitesCard() = top.card("Blokirane stranice") {
        val err = TextView(context).apply { setTextColor(C.ERROR); textSize = 13f }
        hbox {
            val inp = input("npr. reddit.com, youtube.com/shorts")
            inp.weight()
            btn("Dodaj", primary = true) {
                val e = Rules.normalize(inp.text.toString())
                when {
                    e.isEmpty() -> err.text = "To ne izgleda kao adresa stranice."
                    e in store.sites -> err.text = "Već je na popisu."
                    else -> { store.sites = store.sites + e; render() }
                }
            }.marginStart(8)
        }
        addView(err)
        val unlocks = store.activeUnlocks()
        if (store.sites.isEmpty()) label("Popis je prazan.", 14f, C.MUTED)
        for (s in store.sites) entryRow(this, s, s, unlocks[s]) { store.sites = store.sites - s }
    }

    private fun appsCard() = top.card("Blokirane aplikacije") {
        val unlocks = store.activeUnlocks()
        if (store.apps.isEmpty()) label("Nijedna. Ovdje možeš blokirati npr. Reddit ili Instagram aplikaciju.", 13f, C.MUTED)
        for (pkg in store.apps) {
            entryRow(this, "app:$pkg", entryLabel("app:$pkg").removeSuffix(" (aplikacija)"), unlocks["app:$pkg"]) {
                store.apps = store.apps - pkg
            }
        }
        btn("+ Dodaj aplikaciju") { pickApp() }.gap(10)
        hbox {
            label("Blokiraj nepodržane preglednike", 14f).weight()
            otherBrowsersSwitch = Switch(context).apply {
                isChecked = store.blockOtherBrowsers
                isEnabled = !store.isLocked() || !isChecked
                setOnCheckedChangeListener { _, on -> store.blockOtherBrowsers = on; if (on) render() }
            }
            addView(otherBrowsersSwitch)
        }.gap(12)
        label("Preglednici čiju adresnu traku Blokator ne zna čitati blokiraju se u cijelosti, da ih ne bi koristio za zaobilaženje.", 12f, C.MUTED)
    }

    private fun entryRow(parent: LinearLayout, entry: String, title: String, unlockedUntil: Long?, remove: () -> Unit) {
        parent.hbox {
            vbox {
                label(title, 15f)
                if (unlockedUntil != null) {
                    label("otključano još ${Rules.fmtDuration(unlockedUntil - System.currentTimeMillis())}", 12f, C.AMBER)
                }
            }.also { addView(it) }.weight()
            btn("Ukloni") {
                confirm("Stvarno maknuti „$title” s popisa?") { remove(); store.removeUnlock(entry); render() }
            }.apply { isEnabled = !store.isLocked(); alpha = if (isEnabled) 1f else 0.4f }
        }.gap(10)
    }

    private fun pickApp() {
        val pm = packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName && it.first !in store.apps }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
        AlertDialog.Builder(this)
            .setTitle("Odaberi aplikaciju")
            .setItems(apps.map { it.second }.toTypedArray()) { _, i ->
                store.apps = store.apps + apps[i].first
                render()
            }
            .setNegativeButton("Odustani", null)
            .show()
    }

    private fun unlocksCard() {
        val unlocks = store.activeUnlocks()
        if (unlocks.isEmpty()) return
        top.card("Trenutno otključano") {
            for ((entry, until) in unlocks) hbox {
                label("${entryLabel(entry)} – još ${Rules.fmtDuration(until - System.currentTimeMillis())}", 14f).weight()
                btn("Blokiraj odmah") { store.removeUnlock(entry); render() }
            }.gap(6)
        }
    }

    private fun statsCard() = bottom.card("Statistika (zadnjih 7 dana)") {
        val stats = store.stats()
        val days = (0 until 7).map { Store.today(System.currentTimeMillis() - it * 86_400_000L) }
        val totals = mutableMapOf<String, Int>()
        for (d in days) stats.optJSONObject(d)?.let { o ->
            o.keys().forEach { k -> totals[k] = (totals[k] ?: 0) + o.optInt(k) }
        }
        if (totals.isEmpty()) {
            label("Još nema blokiranih pokušaja. Bravo! 🎉", 14f, C.MUTED)
        } else {
            val today = stats.optJSONObject(days[0])
            for ((k, v) in totals.entries.sortedByDescending { it.value }) hbox {
                label(entryLabel(k), 14f).weight()
                label("danas ${today?.optInt(k) ?: 0} · 7 dana $v", 13f, C.MUTED)
            }.gap(6)
        }
        label("Otključavanja danas: ${store.unlocksToday()}/${store.maxUnlocksPerDay}", 13f, C.MUTED).gap(10)
    }

    // ------------------------------------------------------------------ postavke (gradi se jednom)

    private fun buildSettings(root: LinearLayout) {
        settingsCard = root.card("Postavke") {
            fun numRow(title: String): EditText {
                var e: EditText? = null
                hbox {
                    label(title, 14f).weight()
                    e = input("", numeric = true).also {
                        it.layoutParams = LinearLayout.LayoutParams(dp(90), LinearLayout.LayoutParams.WRAP_CONTENT)
                    }
                }.gap(8)
                return e!!
            }
            waitIn = numRow("Čekanje prije otključavanja (s)")
            maxMinIn = numRow("Najdulje otključavanje (min)")
            perDayIn = numRow("Otključavanja dnevno")
            label("Rečenica koju moraš prepisati", 13f, C.MUTED).gap(12)
            phraseIn = input("").apply { isSingleLine = false; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE }
            phraseIn.gap(6)

            label("Raspored", 16f, bold = true).gap(18)
            hbox {
                label("Blokiraj samo u odabrano vrijeme", 14f).weight()
                schedSwitch = Switch(context).also { addView(it) }
            }.gap(6)
            for (row in listOf(listOf(1, 2, 3, 4), listOf(5, 6, 0))) hbox {
                for (d in row) {
                    val cb = CheckBox(context).apply { text = dayNames[d]; setTextColor(C.TEXT) }
                    dayBoxes[d] = cb
                    addView(cb)
                    cb.marginStart(if (d == row.first()) 0 else 8)
                }
            }
            hbox {
                label("od", 14f)
                startBtn = btn("08:00") { pickTime(startBtn) }.marginStart(8) as Button
                label("do", 14f).marginStart(12)
                endBtn = btn("17:00") { pickTime(endBtn) }.marginStart(8) as Button
            }.gap(8)
            label("Može i preko ponoći, npr. 22:00 – 07:00.", 12f, C.MUTED).gap(4)

            saveBtn = btn("Spremi postavke", primary = true) { save() }
            saveBtn.gap(16)
        }
    }

    private fun fillSettings() {
        waitIn.setText(store.waitSeconds.toString())
        maxMinIn.setText(store.maxUnlockMinutes.toString())
        perDayIn.setText(store.maxUnlocksPerDay.toString())
        phraseIn.setText(store.phrase)
        schedSwitch.isChecked = store.schedEnabled
        val days = store.schedDays
        dayBoxes.forEach { (d, cb) -> cb.isChecked = d in days }
        startBtn.text = store.schedStart
        endBtn.text = store.schedEnd
    }

    private fun setSettingsEnabled(on: Boolean) {
        listOf<View>(waitIn, maxMinIn, perDayIn, phraseIn, schedSwitch, startBtn, endBtn, saveBtn)
            .plus(dayBoxes.values)
            .forEach { it.isEnabled = on; it.alpha = if (on) 1f else 0.45f }
    }

    private fun pickTime(b: Button) {
        val (h, m) = b.text.split(":").map { it.toIntOrNull() ?: 0 }
        TimePickerDialog(this, { _, hh, mm -> b.text = "%02d:%02d".format(hh, mm) }, h, m, true).show()
    }

    private fun save() {
        if (store.isLocked()) return
        fun num(e: EditText, min: Int, max: Int, def: Int) = (e.text.toString().toIntOrNull() ?: def).coerceIn(min, max)
        store.waitSeconds = num(waitIn, 0, 600, 30)
        store.maxUnlockMinutes = num(maxMinIn, 1, 120, 10)
        store.maxUnlocksPerDay = num(perDayIn, 0, 50, 3)
        phraseIn.text.toString().trim().takeIf { it.isNotEmpty() }?.let { store.phrase = it }
        store.schedEnabled = schedSwitch.isChecked
        store.schedDays = dayBoxes.filterValues { it.isChecked }.keys
        store.schedStart = startBtn.text.toString()
        store.schedEnd = endBtn.text.toString()
        fillSettings()
        render()
        Toast.makeText(this, "✓ Spremljeno", Toast.LENGTH_SHORT).show()
    }

    private fun confirm(msg: String, onYes: () -> Unit) {
        AlertDialog.Builder(this).setMessage(msg)
            .setPositiveButton("Da") { _, _ -> onYes() }
            .setNegativeButton("Ne", null)
            .show()
    }
}
