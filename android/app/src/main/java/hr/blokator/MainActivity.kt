package hr.blokator

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var store: Store
    /** Povećava se pri svakoj promjeni i povratku u aplikaciju, da se ekrani ponovno pročitaju iz Storea. */
    private val rev = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        store = Store(this)
        setContent { BlokatorTheme { App(store, rev) } }
    }

    override fun onResume() {
        super.onResume()
        rev.intValue++
    }
}

private enum class Tab(val label: Int, val icon: ImageVector) {
    Home(R.string.nav_home, Icons.Rounded.Home),
    Lists(R.string.nav_lists, Icons.AutoMirrored.Rounded.List),
    Stats(R.string.nav_stats, Icons.Rounded.BarChart),
    Settings(R.string.nav_settings, Icons.Rounded.Settings),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App(store: Store, rev: androidx.compose.runtime.MutableIntState) {
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var showAdd by remember { mutableStateOf(false) }
    val refresh: () -> Unit = { rev.intValue++ }

    // odbrojavanja (strogi način, otključavanja) se osvježavaju same
    LaunchedEffect(Unit) { while (true) { delay(15_000); rev.intValue++ } }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Text(
                    if (tab == Tab.Home) stringResource(R.string.app_name) else stringResource(tab.label),
                    fontWeight = FontWeight.Medium,
                )
            })
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == Tab.Lists) FloatingActionButton(onClick = { showAdd = true }) {
                Icon(Icons.Rounded.Add, stringResource(R.string.add))
            }
        },
    ) { pad ->
        val r = rev.intValue
        Box(Modifier.padding(pad)) {
            when (tab) {
                Tab.Home -> HomeScreen(store, r, refresh)
                Tab.Lists -> ListsScreen(store, r, refresh)
                Tab.Stats -> StatsScreen(store, r)
                Tab.Settings -> SettingsScreen(store, r, refresh)
            }
        }
    }
    if (showAdd) AddSheet(store, onDismiss = { showAdd = false; refresh() })
}

// ------------------------------------------------------------------ Početna

private fun Context.isServiceEnabled(): Boolean {
    val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
    val me = ComponentName(this, BlockerService::class.java)
    return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
}

/** Popularne aplikacije za prvi odabir; nude se samo one koje su instalirane. */
private val SUGGESTED_APPS = listOf(
    "com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.google.android.youtube",
    "com.facebook.katana", "com.reddit.frontpage", "com.twitter.android", "com.snapchat.android",
    "com.instagram.barcelona", "tv.twitch.android.app", "com.pinterest", "com.netflix.mediaclient",
)
private val SUGGESTED_SITES = listOf("reddit.com", "youtube.com", "facebook.com")

/** Početna uvijek nudi jedan glavni gumb: odaberi → uključi → dodaj još. */
@Composable
private fun HomeScreen(store: Store, rev: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val on = remember(rev) { ctx.isServiceEnabled() }
    val entries = remember(rev) { store.apps.map { "app:$it" } + store.sites }
    LaunchedEffect(on) { if (on) store.wasOn = true }
    when {
        entries.isEmpty() -> PickScreen(store, refresh)
        !on -> TurnOnScreen(store, rev, entries, refresh)
        else -> DailyScreen(store, rev, refresh)
    }
}

/** Veliki glavni gumb. */
@Composable
private fun PrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        if (icon != null) { Icon(icon, null); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** Sadržaj koji se pomiče, s glavnim gumbom uvijek vidljivim na dnu. */
@Composable
private fun WithBottomButton(button: @Composable () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
        Box(Modifier.padding(vertical = 12.dp)) { button() }
    }
}

// 1. ništa nije na popisu
@Composable
private fun PickScreen(store: Store, refresh: () -> Unit) {
    val ctx = LocalContext.current
    var picked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var showAdd by remember { mutableStateOf(false) }
    val suggestions = remember {
        SUGGESTED_APPS.filter { it != ctx.packageName && ctx.packageManager.getLaunchIntentForPackage(it) != null }
            .take(5).map { "app:$it" } + SUGGESTED_SITES
    }
    fun savePicked() {
        store.apps = (store.apps + picked.filter { it.startsWith("app:") }.map { it.removePrefix("app:") }).distinct()
        store.sites = (store.sites + picked.filterNot { it.startsWith("app:") }).distinct()
    }

    WithBottomButton(button = {
        PrimaryButton(
            if (picked.isEmpty()) stringResource(R.string.pick_one) else stringResource(R.string.block_picked, picked.size),
            enabled = picked.isNotEmpty(),
        ) { savePicked(); refresh() }
    }) {
        Column(Modifier.padding(horizontal = 8.dp)) {
            Text(stringResource(R.string.pick_title), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.pick_desc), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard(null) {
            val colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            suggestions.forEach { e ->
                val sel = e in picked
                ListItem(
                    headlineContent = { Text(ctx.entryLabel(e)) },
                    leadingContent = { EntryAvatar(e) },
                    trailingContent = { Checkbox(checked = sel, onCheckedChange = null) },
                    modifier = Modifier.toggleable(sel, role = Role.Checkbox) { picked = if (it) picked + e else picked - e },
                    colors = colors,
                )
            }
            ListItem(
                headlineContent = { Text(stringResource(R.string.something_else)) },
                leadingContent = { Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Search, null) } },
                trailingContent = { Icon(Icons.Rounded.ChevronRight, null) },
                modifier = Modifier.clickable { showAdd = true },
                colors = colors,
            )
        }
    }
    if (showAdd) AddSheet(store, onDismiss = {
        showAdd = false
        // ako je nešto dodano, ne gubi ono što je već označeno
        if (store.sites.isNotEmpty() || store.apps.isNotEmpty()) savePicked()
        refresh()
    })
}

// 2. popis postoji, ali usluga nije uključena
@Composable
private fun TurnOnScreen(store: Store, rev: Int, entries: List<String>, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var disclosure by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    val returning = remember(rev) { store.wasOn }

    WithBottomButton(button = {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(onClick = { help = true }) { Text(stringResource(R.string.grey_switch)) }
            PrimaryButton(stringResource(R.string.turn_on_blocking), icon = Icons.Rounded.Shield) { disclosure = true }
        }
    }) {
        val names = entries.take(3).map { ctx.entryLabel(it) }.joinToString(", ") + if (entries.size > 3) " +${entries.size - 3}" else ""
        StatusCard(
            ok = if (returning) false else null,
            title = stringResource(if (returning) R.string.status_off else R.string.one_more_step),
            text = stringResource(R.string.waiting_to_block, names),
        )
        if (!returning) SectionCard(null) {
            val colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow)
            ListItem(
                headlineContent = { Text(stringResource(R.string.step_pick)) },
                leadingContent = { Icon(Icons.Rounded.CheckCircle, null, tint = c.primary) }, colors = colors,
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.turn_on_blocking), fontWeight = FontWeight.Medium) },
                supportingContent = { Text(stringResource(R.string.step_turn_on_desc)) },
                leadingContent = { Icon(Icons.Rounded.RadioButtonUnchecked, null) }, colors = colors,
                modifier = Modifier.clickable { disclosure = true },
            )
        }
        if (returning || store.isLocked()) StrictCard(store, refresh)
    }

    if (help) AlertDialog(
        onDismissRequest = { help = false },
        title = { Text(stringResource(R.string.grey_switch)) },
        text = { Text(stringResource(R.string.grey_switch_text)) },
        confirmButton = {
            TextButton(onClick = {
                help = false
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }) { Text(stringResource(R.string.btn_app_info)) }
        },
        dismissButton = { TextButton(onClick = { help = false }) { Text(stringResource(R.string.cancel)) } },
    )

    if (disclosure) AlertDialog(
        onDismissRequest = { disclosure = false },
        icon = { Icon(Icons.Rounded.Shield, null) },
        title = { Text(stringResource(R.string.disclosure_title)) },
        text = { Text(stringResource(R.string.disclosure_text), Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = {
            TextButton(onClick = { disclosure = false; ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
                Text(stringResource(R.string.disclosure_agree))
            }
        },
        dismissButton = { TextButton(onClick = { disclosure = false }) { Text(stringResource(R.string.disclosure_decline)) } },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
    )
}

// 3. sve radi
@Composable
private fun DailyScreen(store: Store, rev: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val c = MaterialTheme.colorScheme
    var showAdd by remember { mutableStateOf(false) }
    val blockedToday = remember(rev) { store.stats().optJSONObject(Store.today())?.let { o -> o.keys().asSequence().sumOf { o.optInt(it) } } ?: 0 }
    val unlocks = remember(rev) { store.activeUnlocks() }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusCard(
            ok = true,
            title = stringResource(R.string.status_on),
            text = stringResource(R.string.status_summary, store.sites.size, store.apps.size),
            note = if (store.scheduleActive()) null else stringResource(R.string.outside_schedule),
        )
        PrimaryButton(stringResource(R.string.block_new), icon = Icons.Rounded.Add) { showAdd = true }

        // brojke
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(stringResource(R.string.blocked_today_label), blockedToday.toString(), Modifier.weight(1f).fillMaxHeight())
            StatTile(stringResource(R.string.unlocks_today_label), "${store.unlocksToday()}/${store.maxUnlocksPerDay}", Modifier.weight(1f).fillMaxHeight())
        }

        // trenutno otključano
        if (unlocks.isNotEmpty()) SectionCard(stringResource(R.string.currently_unlocked)) {
            unlocks.forEach { (entry, until) ->
                ListItem(
                    headlineContent = { Text(ctx.entryLabel(entry)) },
                    supportingContent = { Text(stringResource(R.string.strict_left, Rules.fmtDuration(until - System.currentTimeMillis()))) },
                    leadingContent = { EntryAvatar(entry) },
                    trailingContent = { TextButton(onClick = { store.removeUnlock(entry); refresh() }) { Text(stringResource(R.string.block_now)) } },
                    colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
                )
            }
        }

        StrictCard(store, refresh)
        Spacer(Modifier.height(8.dp))
    }
    if (showAdd) AddSheet(store, onDismiss = { showAdd = false; refresh() })
}

/** ok: true = radi, false = ugašeno, null = postavljanje još nije gotovo. */
@Composable
private fun StatusCard(ok: Boolean?, title: String, text: String, note: String? = null) {
    val c = MaterialTheme.colorScheme
    val bg = when (ok) { true -> c.primaryContainer; false -> c.errorContainer; null -> c.secondaryContainer }
    val fg = when (ok) { true -> c.onPrimaryContainer; false -> c.onErrorContainer; null -> c.onSecondaryContainer }
    val warn = ok == false
    Card(
        colors = CardDefaults.cardColors(containerColor = bg),
        shape = RoundedCornerShape(28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(if (warn) c.error else c.primary), contentAlignment = Alignment.Center) {
                Icon(if (warn) Icons.Rounded.Warning else Icons.Rounded.Shield, null, Modifier.size(36.dp), tint = if (warn) c.onError else c.onPrimary)
            }
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = fg, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = fg, textAlign = TextAlign.Center)
            if (note != null) {
                Spacer(Modifier.height(8.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = fg, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun StrictCard(store: Store, refresh: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var lockDialog by remember { mutableStateOf(false) }
    if (store.isLocked()) {
        Card(colors = CardDefaults.cardColors(containerColor = c.tertiaryContainer), shape = RoundedCornerShape(24.dp)) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.strict_on_title), fontWeight = FontWeight.Medium) },
                supportingContent = { Text(stringResource(R.string.strict_on_text, Rules.fmtDuration(store.lockUntil - System.currentTimeMillis()))) },
                leadingContent = { Icon(Icons.Rounded.Lock, null) },
                colors = ListItemDefaults.colors(containerColor = c.tertiaryContainer),
            )
        }
    } else SectionCard(null) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.strict_title), fontWeight = FontWeight.Medium) },
            supportingContent = { Text(stringResource(R.string.strict_short)) },
            leadingContent = { Icon(Icons.Rounded.Lock, null) },
            trailingContent = { Icon(Icons.Rounded.ChevronRight, null) },
            modifier = Modifier.clickable { lockDialog = true },
            colors = ListItemDefaults.colors(containerColor = c.surfaceContainerLow),
        )
    }
    if (lockDialog) LockDialog(onDismiss = { lockDialog = false }) { h ->
        store.lockUntil = System.currentTimeMillis() + h * 3_600_000L
        store.clearUnlocks()
        lockDialog = false
        refresh()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LockDialog(onDismiss: () -> Unit, onLock: (Int) -> Unit) {
    var hours by remember { mutableIntStateOf(8) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text(stringResource(R.string.strict_title)) },
        text = {
            Column {
                Text(stringResource(R.string.lock_confirm, hours))
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.lock_for), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 4, 8, 12, 24, 48).forEach { h ->
                        FilterChip(selected = hours == h, onClick = { hours = h }, label = { Text(stringResource(R.string.hours_fmt, h)) })
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { onLock(hours) }) { Text(stringResource(R.string.lock)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SectionCard(title: String?, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            if (title != null) Text(
                title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            content()
        }
    }
}

// ------------------------------------------------------------------ Popis

@Composable
private fun ListsScreen(store: Store, rev: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val locked = store.isLocked()
    val unlocks = remember(rev) { store.activeUnlocks() }
    var toRemove by remember { mutableStateOf<String?>(null) }
    val entries = remember(rev) { store.sites + store.apps.map { "app:$it" } }

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)) {
        item {
            Text(
                stringResource(R.string.lists_hint), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp),
            )
        }
        item { Header(stringResource(R.string.blocked_sites), Icons.Rounded.Language) }
        if (store.sites.isEmpty()) item { Empty(stringResource(R.string.empty_sites)) }
        items(entries.filterNot { it.startsWith("app:") }, key = { it }) { e ->
            EntryRow(ctx, e, unlocks[e], locked) { toRemove = e }
        }
        item { Header(stringResource(R.string.blocked_apps), Icons.Rounded.Apps) }
        if (store.apps.isEmpty()) item { Empty(stringResource(R.string.no_apps)) }
        items(entries.filter { it.startsWith("app:") }, key = { it }) { e ->
            EntryRow(ctx, e, unlocks[e], locked) { toRemove = e }
        }
    }

    toRemove?.let { e ->
        val name = ctx.entryLabel(e, withSuffix = false)
        AlertDialog(
            onDismissRequest = { toRemove = null },
            text = { Text(stringResource(R.string.remove_confirm, name)) },
            confirmButton = {
                TextButton(onClick = {
                    if (e.startsWith("app:")) store.apps = store.apps - e.removePrefix("app:") else store.sites = store.sites - e
                    store.removeUnlock(e)
                    toRemove = null
                    refresh()
                }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { toRemove = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Header(text: String, icon: ImageVector) {
    Row(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Empty(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
}

@Composable
private fun EntryRow(ctx: Context, entry: String, unlockedUntil: Long?, locked: Boolean, onRemove: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        ListItem(
            headlineContent = { Text(ctx.entryLabel(entry, withSuffix = false)) },
            supportingContent = unlockedUntil?.let {
                { Text(stringResource(R.string.unlocked_for, Rules.fmtDuration(it - System.currentTimeMillis())), color = MaterialTheme.colorScheme.tertiary) }
            },
            leadingContent = { EntryAvatar(entry) },
            trailingContent = {
                IconButton(onClick = onRemove, enabled = !locked) { Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.remove)) }
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        )
    }
}

// ------------------------------------------------------------------ Dodavanje

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddSheet(store: Store, onDismiss: () -> Unit) {
    var mode by remember { mutableStateOf("") }
    when (mode) {
        "" -> ModalBottomSheet(onDismissRequest = onDismiss) {
            Text(stringResource(R.string.add_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            ListItem(
                headlineContent = { Text(stringResource(R.string.website)) },
                supportingContent = { Text(stringResource(R.string.site_option_desc)) },
                leadingContent = { Icon(Icons.Rounded.Language, null) },
                modifier = Modifier.clickable { mode = "site" },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.app)) },
                supportingContent = { Text(stringResource(R.string.app_option_desc)) },
                leadingContent = { Icon(Icons.Rounded.Apps, null) },
                modifier = Modifier.clickable { mode = "app" },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
            Spacer(Modifier.height(32.dp))
        }
        "site" -> AddSiteDialog(store, onDismiss)
        "app" -> AppPicker(store, onDismiss)
    }
}

@Composable
private fun AddSiteDialog(store: Store, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<Int?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Language, null) },
        title = { Text(stringResource(R.string.add_site)) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it; err = null }, singleLine = true,
                placeholder = { Text(stringResource(R.string.site_hint)) },
                isError = err != null,
                supportingText = err?.let { { Text(stringResource(it)) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            )
        },
        confirmButton = {
            Button(onClick = {
                val e = Rules.normalize(text)
                when {
                    e.isEmpty() -> err = R.string.invalid_site
                    e in store.sites -> err = R.string.already_listed
                    else -> { store.sites = store.sites + e; onDismiss() }
                }
            }) { Text(stringResource(R.string.add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun AppPicker(store: Store, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf("") }
    val apps = remember {
        val pm = ctx.packageManager
        pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ctx.packageName && it.first !in store.apps }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pick_app)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    placeholder = { Text(stringResource(R.string.search_apps)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.height(360.dp)) {
                    items(apps.filter { query.isBlank() || it.second.contains(query, ignoreCase = true) }, key = { it.first }) { (pkg, name) ->
                        ListItem(
                            headlineContent = { Text(name) },
                            leadingContent = { EntryAvatar("app:$pkg", 36.dp) },
                            modifier = Modifier.clickable { store.apps = store.apps + pkg; onDismiss() },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ------------------------------------------------------------------ Statistika

@Composable
private fun StatsScreen(store: Store, rev: Int) {
    val ctx = LocalContext.current
    val dayNames = remember { dayNames(ctx) }
    val stats = remember(rev) { store.stats() }
    val now = System.currentTimeMillis()
    val days = (6 downTo 0).map { now - it * 86_400_000L }
    val perDay = days.map { ms -> stats.optJSONObject(Store.today(ms))?.let { o -> o.keys().asSequence().sumOf { o.optInt(it) } } ?: 0 }
    val totals = mutableMapOf<String, Int>()
    days.forEach { ms -> stats.optJSONObject(Store.today(ms))?.let { o -> o.keys().forEach { k -> totals[k] = (totals[k] ?: 0) + o.optInt(k) } } }
    val today = stats.optJSONObject(Store.today())

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(stringResource(R.string.last_7_days)) {
            val max = (perDay.maxOrNull() ?: 0).coerceAtLeast(1)
            Row(
                Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom,
            ) {
                days.forEachIndexed { i, ms ->
                    val last = i == days.lastIndex
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Text(perDay[i].toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            Box(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                    .fillMaxHeight((perDay[i].toFloat() / max).coerceAtLeast(0.04f))
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (last) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val cal = Calendar.getInstance().apply { timeInMillis = ms }
                        Text(dayNames[cal.get(Calendar.DAY_OF_WEEK) - 1], style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (last) FontWeight.Medium else FontWeight.Normal)
                    }
                }
            }
        }
        SectionCard(stringResource(R.string.by_site)) {
            if (totals.isEmpty()) Text(
                stringResource(R.string.no_stats), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp),
            )
            totals.entries.sortedByDescending { it.value }.forEach { (k, v) ->
                ListItem(
                    headlineContent = { Text(ctx.entryLabel(k)) },
                    supportingContent = { Text(stringResource(R.string.stats_row, today?.optInt(k) ?: 0, v)) },
                    leadingContent = { EntryAvatar(k) },
                    trailingContent = { Text(v.toString(), style = MaterialTheme.typography.titleMedium) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** Kratki nazivi dana na jeziku aplikacije; 0 = nedjelja. */
private fun dayNames(ctx: Context): List<String> {
    val w = java.text.DateFormatSymbols(ctx.resources.configuration.locales[0]).shortWeekdays
    return List(7) { w[it + 1].replaceFirstChar(Char::uppercase) }
}

// ------------------------------------------------------------------ Postavke

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(store: Store, rev: Int, refresh: () -> Unit) {
    val ctx = LocalContext.current
    val dayNames = remember { dayNames(ctx) }
    val enabled = !store.isLocked()
    var wait by remember(rev) { mutableStateOf(store.waitSeconds.toFloat()) }
    var maxMin by remember(rev) { mutableStateOf(store.maxUnlockMinutes.toFloat()) }
    var perDay by remember(rev) { mutableStateOf(store.maxUnlocksPerDay.toFloat()) }
    var phrase by remember { mutableStateOf(store.phrase) }
    var timeFor by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!enabled) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), shape = RoundedCornerShape(20.dp)) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_locked)) },
                leadingContent = { Icon(Icons.Rounded.Lock, null) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            )
        }

        SectionCard(stringResource(R.string.section_unlocking)) {
            SliderRow(Icons.Rounded.Timer, stringResource(R.string.wait_label), stringResource(R.string.seconds_fmt, wait.toInt()),
                wait, 0f..300f, enabled, { wait = (it / 5).roundToInt() * 5f }) { store.waitSeconds = wait.toInt() }
            SliderRow(Icons.Rounded.LockOpen, stringResource(R.string.max_unlock_label), stringResource(R.string.minutes_short, maxMin.toInt()),
                maxMin, 1f..60f, enabled, { maxMin = it.roundToInt().toFloat() }) { store.maxUnlockMinutes = maxMin.toInt() }
            SliderRow(Icons.Rounded.Lock, stringResource(R.string.per_day_label), perDay.toInt().toString(),
                perDay, 0f..10f, enabled, { perDay = it.roundToInt().toFloat() }) { store.maxUnlocksPerDay = perDay.toInt() }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = phrase, enabled = enabled,
                    onValueChange = { phrase = it; it.trim().takeIf(String::isNotEmpty)?.let { p -> store.phrase = p } },
                    label = { Text(stringResource(R.string.phrase_label)) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2,
                )
            }
        }

        SectionCard(null) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.block_other_browsers)) },
                supportingContent = { Text(stringResource(R.string.other_browsers_desc)) },
                leadingContent = { Icon(Icons.Rounded.Language, null) },
                trailingContent = {
                    Switch(
                        checked = store.blockOtherBrowsers,
                        enabled = enabled || !store.blockOtherBrowsers,
                        onCheckedChange = { store.blockOtherBrowsers = it; refresh() },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            )
        }

        SectionCard(stringResource(R.string.schedule)) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.schedule_enable)) },
                supportingContent = { Text(stringResource(R.string.schedule_hint)) },
                leadingContent = { Icon(Icons.Rounded.Schedule, null) },
                trailingContent = { Switch(store.schedEnabled, { store.schedEnabled = it; refresh() }, enabled = enabled) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            )
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val sel = store.schedDays
                listOf(1, 2, 3, 4, 5, 6, 0).forEach { d ->
                    FilterChip(
                        selected = d in sel, enabled = enabled,
                        onClick = { store.schedDays = if (d in sel) sel - d else sel + d; refresh() },
                        label = { Text(dayNames[d]) },
                    )
                }
            }
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.from))
                OutlinedButton(onClick = { timeFor = "start" }, enabled = enabled) { Text(store.schedStart) }
                Text(stringResource(R.string.to))
                OutlinedButton(onClick = { timeFor = "end" }, enabled = enabled) { Text(store.schedEnd) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    timeFor?.let { which ->
        val cur = if (which == "start") store.schedStart else store.schedEnd
        TimeDialog(cur, onDismiss = { timeFor = null }) { t ->
            if (which == "start") store.schedStart = t else store.schedEnd = t
            timeFor = null
            refresh()
        }
    }
}

@Composable
private fun SliderRow(
    icon: ImageVector, title: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>,
    enabled: Boolean, onChange: (Float) -> Unit, onDone: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(12.dp))
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(valueText, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
        Slider(value = value, onValueChange = onChange, onValueChangeFinished = onDone, valueRange = range, enabled = enabled)
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val (h, m) = current.split(":").map { it.toIntOrNull() ?: 0 }
    val state = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state) },
        confirmButton = { TextButton(onClick = { onPick("%02d:%02d".format(state.hour, state.minute)) }) { Text(stringResource(android.R.string.ok)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
