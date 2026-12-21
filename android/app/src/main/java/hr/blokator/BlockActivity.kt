package hr.blokator

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Zaslon blokade s otključavanjem: čekanje → prepisivanje rečenice → ograničeno vrijeme. */
class BlockActivity : ComponentActivity() {

    companion object {
        const val EXTRA_ENTRY = "entry"
        const val EXTRA_URL = "url"
        const val EXTRA_BROWSER = "browser"
        @Volatile var visible = false
    }

    private lateinit var store: Store
    private val target = mutableStateOf(Target("", "", ""))
    /** Odbrojavanje teče samo dok je zaslon vidljiv. */
    private val resumed = mutableStateOf(false)

    data class Target(val entry: String, val url: String, val browser: String, val nonce: Long = System.nanoTime())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store(this)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leave()
        })
        load(intent)
        setContent { BlokatorTheme { BlockScreen(store, target.value, resumed.value, ::leave, ::goHome, ::finish) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        load(intent)
    }

    override fun onResume() {
        super.onResume()
        visible = true
        resumed.value = true
    }

    override fun onPause() {
        super.onPause()
        visible = false
        resumed.value = false
    }

    private fun load(i: Intent) {
        target.value = Target(
            i.getStringExtra(EXTRA_ENTRY).orEmpty(),
            i.getStringExtra(EXTRA_URL).orEmpty(),
            i.getStringExtra(EXTRA_BROWSER).orEmpty(),
        )
    }

    /** U pregledniku otvori neutralnu stranicu (ista kartica za Blokator, da se ne gomilaju), inače početni zaslon. */
    private fun leave() {
        val browserPkg = target.value.browser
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

private enum class Phase { Closed, Waiting, Phrase }

@Composable
private fun BlockScreen(
    store: Store, t: BlockActivity.Target, resumed: Boolean,
    leave: () -> Unit, goHome: () -> Unit, done: () -> Unit,
) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    val quotes = stringArrayResource(R.array.quotes)
    val quote = remember(t.nonce) { quotes.random() }
    var phase by remember(t.nonce) { mutableStateOf(Phase.Closed) }
    val name = ctx.entryLabel(t.entry)
    val scroll = rememberScrollState()
    // kad se otvori otključavanje, pomakni ekran do njega
    LaunchedEffect(phase) { if (phase != Phase.Closed) { delay(150); scroll.animateScrollTo(scroll.maxValue) } }

    Surface(Modifier.fillMaxSize(), color = c.surface) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(scroll).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            Box(Modifier.size(96.dp).clip(CircleShape).background(c.errorContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Block, null, Modifier.size(52.dp), tint = c.onErrorContainer)
            }
            Spacer(Modifier.height(24.dp))
            Text(stringResource(R.string.is_blocked, name), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
            if (t.url.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(t.url, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 2)
            }
            Spacer(Modifier.height(28.dp))
            Card(
                Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = c.secondaryContainer),
            ) {
                Text(
                    quote, Modifier.padding(24.dp).fillMaxWidth(), style = MaterialTheme.typography.titleMedium,
                    fontStyle = FontStyle.Italic, textAlign = TextAlign.Center, color = c.onSecondaryContainer,
                )
            }
            Spacer(Modifier.height(16.dp))
            val n = remember(t.nonce) { store.blocksOn(Store.today(), t.entry) }
            Text(stringResource(R.string.attempts_today, n), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)

            Spacer(Modifier.height(32.dp))
            if (t.browser.isNotEmpty()) {
                Button(onClick = leave, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.back_to_browser)) }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = goHome, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.home_screen)) }
            } else {
                Button(onClick = goHome, Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.close_go_home)) }
            }
            Spacer(Modifier.height(8.dp))
            if (phase == Phase.Closed) {
                TextButton(onClick = { phase = if (store.waitSeconds > 0) Phase.Waiting else Phase.Phrase }) {
                    Text(stringResource(R.string.need_access))
                }
            } else {
                Spacer(Modifier.height(8.dp))
                UnlockCard(store, t, resumed, phase, onPhrase = { phase = Phase.Phrase }, done = done)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun UnlockCard(
    store: Store, t: BlockActivity.Target, resumed: Boolean, phase: Phase,
    onPhrase: () -> Unit, done: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val used = store.unlocksToday()
    val max = store.maxUnlocksPerDay
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = c.surfaceContainerHigh)) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                store.isLocked() -> {
                    Icon(Icons.Rounded.Lock, null, tint = c.tertiary)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.strict_pill), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.strict_no_unlock, Rules.fmtDuration(store.lockUntil - System.currentTimeMillis())),
                        textAlign = TextAlign.Center, color = c.onSurfaceVariant,
                    )
                }
                used >= max -> Text(stringResource(R.string.no_unlocks_left, used, max), textAlign = TextAlign.Center)
                phase == Phase.Waiting -> Countdown(store.waitSeconds, resumed, used, max, onPhrase)
                else -> PhraseForm(store, t, done)
            }
        }
    }
}

@Composable
private fun Countdown(total: Int, resumed: Boolean, used: Int, max: Int, onDone: () -> Unit) {
    var left by remember { mutableIntStateOf(total) }
    LaunchedEffect(resumed) {
        while (resumed && left > 0) { delay(1_000); left-- }
        if (left <= 0) onDone()
    }
    Text(stringResource(R.string.wait_info, used, max), style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Spacer(Modifier.height(20.dp))
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { left / total.toFloat() }, modifier = Modifier.size(140.dp), strokeWidth = 10.dp,
            trackColor = MaterialTheme.colorScheme.secondaryContainer,
        )
        Text(left.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Medium)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PhraseForm(store: Store, t: BlockActivity.Target, done: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val phrase = remember { store.phrase }
    val maxMin = maxOf(1, store.maxUnlockMinutes)
    val options = remember { (1..maxMin).filter { it <= 5 || it % 5 == 0 || it == maxMin } }
    var minutes by remember { mutableIntStateOf(options.lastOrNull { it <= 5 } ?: options.first()) }
    var typed by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
    val ok = norm(typed) == norm(phrase)

    Text(stringResource(R.string.type_phrase), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
    Surface(shape = RoundedCornerShape(16.dp), color = c.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
        Text(phrase, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge)
    }
    Spacer(Modifier.height(12.dp))
    CompositionLocalProvider(LocalTextToolbar provides NoTextToolbar) {
        OutlinedTextField(
            value = typed,
            onValueChange = { if (isTypedByHand(typed, it)) typed = it },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
            minLines = 2,
        )
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.unlock_for), style = MaterialTheme.typography.labelLarge, modifier = Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { m ->
            FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text(stringResource(R.string.minutes_fmt, m)) })
        }
    }
    Spacer(Modifier.height(16.dp))
    Button(
        onClick = { val e = store.tryUnlock(t.entry, minutes); if (e != null) err = e else done() },
        enabled = ok, modifier = Modifier.fillMaxWidth().height(52.dp),
    ) { Text(stringResource(R.string.unlock)) }
    err?.let {
        Spacer(Modifier.height(8.dp))
        Text(it, color = c.error, style = MaterialTheme.typography.bodySmall)
    }
}
