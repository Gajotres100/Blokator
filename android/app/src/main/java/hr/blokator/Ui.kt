package hr.blokator

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Mali pomoćnici za izradu sučelja iz koda (bez XML layouta i bez vanjskih biblioteka). */
object C {
    const val BG = 0xFF14161A.toInt()
    const val PANEL = 0xFF1D2026.toInt()
    const val LINE = 0xFF2C3038.toInt()
    const val TEXT = 0xFFE7E9EE.toInt()
    const val MUTED = 0xFF9AA1AD.toInt()
    const val ACCENT = 0xFFE0533F.toInt()
    const val AMBER = 0xFFF0B14A.toInt()
    const val OK = 0xFF4CAF7A.toInt()
    const val ERROR = 0xFFFF8A7A.toInt()
}

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

fun Context.vbox(padDp: Int = 0, block: LinearLayout.() -> Unit = {}) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    setPadding(dp(padDp), dp(padDp), dp(padDp), dp(padDp))
    block()
}

fun ViewGroup.hbox(block: LinearLayout.() -> Unit = {}) = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    block()
}.also { addView(it) }

fun ViewGroup.label(
    text: CharSequence, size: Float = 15f, color: Int = C.TEXT, bold: Boolean = false,
) = TextView(context).apply {
    this.text = text
    textSize = size
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
    setLineSpacing(0f, 1.15f)
}.also { addView(it) }

fun rounded(fill: Int, stroke: Int, radiusPx: Float, strokePx: Int = 2) = GradientDrawable().apply {
    setColor(fill)
    cornerRadius = radiusPx
    setStroke(strokePx, stroke)
}

fun ViewGroup.btn(text: String, primary: Boolean = false, onClick: (View) -> Unit) = Button(context).apply {
    this.text = text
    isAllCaps = false
    textSize = 14f
    setTextColor(if (primary) 0xFFFFFFFF.toInt() else C.TEXT)
    background = rounded(if (primary) C.ACCENT else 0xFF262A31.toInt(), if (primary) C.ACCENT else C.LINE, context.dp(10).toFloat())
    setPadding(context.dp(14), 0, context.dp(14), 0)
    minHeight = context.dp(44)
    minimumHeight = context.dp(44)
    stateListAnimator = null
    setOnClickListener(onClick)
}.also { addView(it) }

fun ViewGroup.link(text: String, onClick: (View) -> Unit) = TextView(context).apply {
    this.text = text
    textSize = 14f
    setTextColor(C.AMBER)
    paint.isUnderlineText = true
    setPadding(0, context.dp(8), 0, context.dp(8))
    setOnClickListener(onClick)
}.also { addView(it) }

fun ViewGroup.input(hint: String, value: String = "", numeric: Boolean = false) = EditText(context).apply {
    this.hint = hint
    setText(value)
    setTextColor(C.TEXT)
    setHintTextColor(C.MUTED)
    textSize = 15f
    isSingleLine = true
    inputType = if (numeric) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
    background = rounded(0xFF262A31.toInt(), C.LINE, context.dp(10).toFloat())
    setPadding(context.dp(12), context.dp(10), context.dp(12), context.dp(10))
}.also { addView(it) }

/** Kartica s naslovom; vraća unutarnji LinearLayout. */
fun ViewGroup.card(title: String? = null, block: LinearLayout.() -> Unit = {}): LinearLayout {
    val c = context.vbox(16) {
        background = rounded(C.PANEL, C.LINE, context.dp(14).toFloat())
        if (title != null) label(title, 18f, bold = true).setPadding(0, 0, 0, context.dp(8))
    }
    addView(c, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        .apply { bottomMargin = context.dp(14) })
    c.block()
    return c
}

fun View.gap(topDp: Int): View {
    (layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = context.dp(topDp)
    return this
}

fun View.weight(w: Float = 1f): View {
    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w)
    return this
}

fun View.marginStart(dp: Int): View {
    val lp = (layoutParams as? LinearLayout.LayoutParams)
        ?: LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    lp.marginStart = context.dp(dp)
    layoutParams = lp
    return this
}

/** Odmak od statusne i navigacijske trake (Android 15 crta preko cijelog zaslona). */
fun View.applySystemInsets(extraDp: Int = 0) {
    val extra = context.dp(extraDp)
    setOnApplyWindowInsetsListener { v, insets ->
        @Suppress("DEPRECATION")
        v.setPadding(
            insets.systemWindowInsetLeft + extra, insets.systemWindowInsetTop + extra,
            insets.systemWindowInsetRight + extra, insets.systemWindowInsetBottom + extra,
        )
        insets
    }
}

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
