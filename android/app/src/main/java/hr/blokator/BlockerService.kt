package hr.blokator

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/**
 * Prati aktivnu aplikaciju i adresnu traku podržanih preglednika.
 * Kad naiđe na blokiranu stranicu ili aplikaciju, preko nje otvori BlockActivity.
 */
class BlockerService : AccessibilityService() {

    private lateinit var store: Store
    private val handler = Handler(Looper.getMainLooper())
    private var lastEntry = ""
    private var lastLaunch = 0L
    private var otherBrowsers: Set<String> = emptySet()

    /** ID-jevi adresne trake po pregledniku (bez "paket:id/"). */
    private val urlBarIds: Map<String, List<String>> = buildMap {
        val chromium = listOf("url_bar")
        listOf(
            "com.android.chrome", "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
            "com.brave.browser", "com.brave.browser_beta", "com.brave.browser_nightly",
            "com.microsoft.emmx", "com.vivaldi.browser", "com.kiwibrowser.browser", "org.chromium.chrome",
        ).forEach { put(it, chromium) }
        val firefox = listOf("mozac_browser_toolbar_url_view", "url_bar_title")
        listOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix").forEach { put(it, firefox) }
        put("org.mozilla.focus", listOf("mozac_browser_toolbar_url_view", "display_url"))
        put("com.sec.android.app.sbrowser", listOf("location_bar_edit_text"))
        put("com.opera.browser", listOf("url_field"))
        put("com.opera.mini.native", listOf("url_field"))
        put("com.duckduckgo.mobile.android", listOf("omnibarTextInput"))
    }

    /** Svakih 15 s ponovno provjeri prozor (npr. kad istekne otključavanje dok si na stranici). */
    private val recheck = object : Runnable {
        override fun run() {
            runCatching { rootInActiveWindow?.packageName?.toString()?.let(::check) }
            handler.postDelayed(this, 15_000)
        }
    }

    override fun onServiceConnected() {
        store = Store(this)
        otherBrowsers = findBrowsers() - urlBarIds.keys - packageName
        handler.postDelayed(recheck, 15_000)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        runCatching { check(pkg) }
    }

    private fun check(pkg: String) {
        if (pkg == packageName || BlockActivity.visible) return

        if (store.isAppBlocked(pkg)) return block("app:$pkg", "")
        if (pkg in otherBrowsers && store.blockOtherBrowsers && store.scheduleActive() &&
            "app:$pkg" !in store.activeUnlocks()
        ) return block("app:$pkg", "")

        val ids = urlBarIds[pkg] ?: return
        val sites = store.blockedSites()
        if (sites.isEmpty()) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return

        for (id in ids) {
            val node = root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").firstOrNull() ?: continue
            if (node.isFocused) return // korisnik upravo tipka u adresnu traku
            if (!node.isVisibleToUser) continue // npr. pregled kartica
            val text = node.text?.toString() ?: continue
            val entry = sites.firstOrNull { Rules.matches(it, text) } ?: return
            return block(entry, text, pkg)
        }
    }

    private fun block(entry: String, url: String, browserPkg: String = "") {
        val now = SystemClock.elapsedRealtime()
        if (entry == lastEntry && now - lastLaunch < 2_000) return
        lastEntry = entry
        lastLaunch = now
        store.recordBlock(entry)
        startActivity(
            Intent(this, BlockActivity::class.java)
                .putExtra(BlockActivity.EXTRA_ENTRY, entry)
                .putExtra(BlockActivity.EXTRA_URL, url)
                .putExtra(BlockActivity.EXTRA_BROWSER, browserPkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        )
    }

    private fun findBrowsers(): Set<String> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        return packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.toSet()
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacks(recheck)
        super.onDestroy()
    }
}
