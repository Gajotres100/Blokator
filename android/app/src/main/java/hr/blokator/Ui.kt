package hr.blokator

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap

/** "app:com.reddit.frontpage" -> "Reddit (app)"; domena ostaje domena. */
fun Context.entryLabel(entry: String, withSuffix: Boolean = true): String {
    if (!entry.startsWith("app:")) return entry
    val pkg = entry.removePrefix("app:")
    return try {
        val name = packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        if (withSuffix) getString(R.string.app_suffix, name) else name
    } catch (_: PackageManager.NameNotFoundException) {
        pkg
    }
}

fun Context.appIcon(pkg: String): ImageBitmap? = try {
    packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
} catch (_: Exception) {
    null
}

/** Ikona unosa: prava ikona aplikacije ili prvo slovo domene u krugu. */
@Composable
fun EntryAvatar(entry: String, size: Dp = 40.dp) {
    val ctx = LocalContext.current
    if (entry.startsWith("app:")) {
        val icon = remember(entry) { ctx.appIcon(entry.removePrefix("app:")) }
        if (icon != null) {
            Image(icon, null, Modifier.size(size).clip(CircleShape))
            return
        }
    }
    val letter = entry.removePrefix("app:").removePrefix("www.").firstOrNull()?.uppercaseChar() ?: '?'
    Box(
        Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            letter.toString(),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Bez izbornika Kopiraj/Zalijepi – za polje u koje se rečenica mora upisati ručno. */
object NoTextToolbar : TextToolbar {
    override val status = TextToolbarStatus.Hidden
    override fun hide() {}
    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {}
}

/**
 * Odbija umetanje više riječi odjednom (lijepljenje, prijedlozi tipkovnice).
 * Vraća true ako je promjena dopuštena.
 */
fun isTypedByHand(old: String, new: String): Boolean {
    if (new.length <= old.length) return true
    var start = 0
    while (start < old.length && old[start] == new[start]) start++
    var endOld = old.length
    var endNew = new.length
    while (endOld > start && endNew > start && old[endOld - 1] == new[endNew - 1]) { endOld--; endNew-- }
    return !new.substring(start, endNew).trim().contains(' ')
}
