package hr.blokator

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.window.OnBackInvokedDispatcher

/** Zaslon blokade s otključavanjem: čekanje → prepisivanje rečenice → ograničeno vrijeme. */
class BlockActivity : Activity() {

    companion object {
        const val EXTRA_ENTRY = "entry"
        const val EXTRA_URL = "url"
        const val EXTRA_BROWSER = "browser"
        @Volatile var visible = false

        private val QUOTES = listOf(
            "Ovo nije pauza. Ovo je navika.",
            "Što si zapravo htio napraviti prije nego si otvorio ovo?",
            "Za pet minuta nećeš se sjetiti ničega što si tu pročitao.",
            "Dosada je znak da ti mozak traži nešto bolje. Daj mu to.",
            "Ustani, popij čašu vode, pa se vrati poslu.",
            "Budući ti će ti biti zahvalan za ovih 30 minuta.",
            "Feed je beskonačan. Tvoj dan nije.",
            "Spusti mobitel i napravi jednu malu stvar s popisa.",
        )
    }

    private lateinit var store: Store
    private var entry = ""
    private var url = ""
    private var browserPkg = ""
    private val handler = Handler(Looper.getMainLooper())
    private var secondsLeft = -1
    private var timerView: TextView? = null
    private lateinit var unlockBox: LinearLayout

    private val tick = object : Runnable {
        override fun run() {
            secondsLeft--
            timerView?.text = secondsLeft.toString()
            if (secondsLeft <= 0) showPhrase() else handler.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { leave() }
        }
        load(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() = leave()

    override fun onResume() {
        super.onResume()
        visible = true
        if (secondsLeft > 0) handler.postDelayed(tick, 1_000) // odbrojavanje teče samo dok je zaslon vidljiv
    }

    override fun onPause() {
        super.onPause()
        visible = false
        handler.removeCallbacks(tick)
    }

    private fun load(i: Intent) {
        handler.removeCallbacks(tick)
        secondsLeft = -1
        entry = i.getStringExtra(EXTRA_ENTRY).orEmpty()
        url = i.getStringExtra(EXTRA_URL).orEmpty()
        browserPkg = i.getStringExtra(EXTRA_BROWSER).orEmpty()
        build()
    }

    private fun build() {
        val name = entryLabel(entry)
        val root = vbox(24) { gravity = Gravity.CENTER_HORIZONTAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(C.BG)
            addView(root)
            applySystemInsets()
        }
        setContentView(scroll)

        root.apply {
            label("🛑", 64f).apply { gravity = Gravity.CENTER }.gap(40)
            label("$name je blokiran", 26f, bold = true).apply { gravity = Gravity.CENTER }.gap(12)
            if (url.isNotEmpty()) label(url, 12f, C.MUTED).apply { gravity = Gravity.CENTER }.gap(6)
            label(QUOTES.random(), 19f).apply {
                gravity = Gravity.CENTER
                setTypeface(typeface, android.graphics.Typeface.ITALIC)
            }.gap(28)
            val n = store.blocksOn(Store.today(), entry)
            label("Danas si ovdje pokušao ući ${n}×.", 14f, C.MUTED).apply { gravity = Gravity.CENTER }.gap(16)

            if (browserPkg.isNotEmpty()) {
                btn("Natrag u preglednik (nova kartica)", primary = true) { leave() }.gap(28)
                btn("Početni zaslon") { goHome() }.gap(10)
            } else {
                btn("Zatvori i idi na početni zaslon", primary = true) { goHome() }.gap(28)
            }
            link("Ipak trebam pristup…") { v ->
                v.visibility = android.view.View.GONE
                showUnlock()
            }.apply { gravity = Gravity.CENTER }.gap(16)
        }
        unlockBox = root.card()
        unlockBox.visibility = android.view.View.GONE
        (unlockBox.layoutParams as LinearLayout.LayoutParams).topMargin = dp(16)
    }

    private fun showUnlock() {
        unlockBox.visibility = android.view.View.VISIBLE
        unlockBox.removeAllViews()
        val used = store.unlocksToday()
        val max = store.maxUnlocksPerDay
        when {
            store.isLocked() -> {
                unlockBox.label("🔒 Strogi način", 16f, C.ERROR, bold = true)
                unlockBox.label("Sam si se zaključao još ${Rules.fmtDuration(store.lockUntil - System.currentTimeMillis())}. Nema otključavanja. 💪")
            }
            used >= max -> unlockBox.label("Danas si već iskoristio sva otključavanja ($used/$max). Sutra je novi dan.")
            else -> {
                unlockBox.label("Otključavanja danas: $used/$max. Pričekaj – vrijeme teče samo dok je ovaj zaslon otvoren.", 13f, C.MUTED)
                secondsLeft = store.waitSeconds
                if (secondsLeft <= 0) return showPhrase()
                timerView = unlockBox.label(secondsLeft.toString(), 44f, bold = true).apply { gravity = Gravity.CENTER }
                handler.postDelayed(tick, 1_000)
            }
        }
    }

    private fun showPhrase() {
        handler.removeCallbacks(tick)
        secondsLeft = 0
        timerView = null
        val phrase = store.phrase
        val maxMin = maxOf(1, store.maxUnlockMinutes)
        unlockBox.removeAllViews()
        unlockBox.label("Prepiši rečenicu (lijepljenje ne radi):", 13f, C.MUTED)
        unlockBox.label(phrase, 15f).apply {
            background = rounded(0xFF262A31.toInt(), C.LINE, dp(8).toFloat())
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }.gap(8)
        val input = NoPasteEditText(this).also { unlockBox.addView(it) }
        input.gap(10)

        val options = (1..maxMin).filter { it <= 5 || it % 5 == 0 || it == maxMin }
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@BlockActivity, android.R.layout.simple_spinner_dropdown_item, options.map { "$it min" })
            setSelection(options.indexOfLast { it <= 5 }.coerceAtLeast(0))
        }
        val err = TextView(this).apply { setTextColor(C.ERROR); textSize = 13f }
        val row = unlockBox.hbox {
            label("Otključaj na", 14f)
            addView(spinner)
        }
        row.gap(10)
        val go = unlockBox.btn("Otključaj", primary = true) {
            val minutes = options[spinner.selectedItemPosition]
            val e = store.tryUnlock(entry, minutes)
            if (e != null) err.text = e else finish()
        }
        go.gap(10)
        go.isEnabled = false
        go.alpha = 0.45f
        unlockBox.addView(err)

        fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val ok = norm(s.toString()) == norm(phrase)
                go.isEnabled = ok
                go.alpha = if (ok) 1f else 0.45f
            }
        })
        input.requestFocus()
    }

    /** U pregledniku otvori neutralnu stranicu (ista kartica za Blokator, da se ne gomilaju), inače početni zaslon. */
    private fun leave() {
        if (browserPkg.isNotEmpty()) {
            val safe = if (browserPkg.startsWith("com.brave")) "https://search.brave.com" else "https://www.google.com"
            val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(safe))
                .setPackage(browserPkg)
                .putExtra(android.provider.Browser.EXTRA_APPLICATION_ID, packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startActivity(i)
                finish()
                return
            } catch (_: android.content.ActivityNotFoundException) {
            }
        }
        goHome()
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

/** Polje bez lijepljenja: blokira "Zalijepi" i umetanje više riječi odjednom (npr. iz međuspremnika tipkovnice). */
class NoPasteEditText(ctx: android.content.Context) : EditText(ctx) {
    private var guard = false

    init {
        setTextColor(C.TEXT)
        textSize = 15f
        background = rounded(0xFF262A31.toInt(), C.LINE, ctx.dp(10).toFloat())
        setPadding(ctx.dp(12), ctx.dp(10), ctx.dp(12), ctx.dp(10))
        isLongClickable = false
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        addTextChangedListener(object : TextWatcher {
            private var before = ""
            private var revert = false
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                if (!guard) before = s.toString()
            }
            override fun onTextChanged(s: CharSequence?, start: Int, b: Int, count: Int) {
                if (guard || s == null) return
                revert = s.subSequence(start, start + count).toString().trim().contains(' ')
            }
            override fun afterTextChanged(s: Editable?) {
                if (!revert || s == null) return
                revert = false
                guard = true
                s.replace(0, s.length, before)
                guard = false
            }
        })
    }

    override fun onTextContextMenuItem(id: Int): Boolean =
        if (id == android.R.id.paste || id == android.R.id.pasteAsPlainText) true
        else super.onTextContextMenuItem(id)
}
