package id.devcoderama.museapk

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/** Komponen form bergaya sheet: judul, input, tombol, dan wadah bottom-sheet. */
internal object FormStyle {

    private fun dp(context: Context, value: Int): Int =
        Math.round(value * context.resources.displayMetrics.density)

    fun sheetFill(theme: AppTheme): Int = theme.sheetFill

    fun sheetStroke(theme: AppTheme): Int = theme.sheetStroke

    /** Gagang kecil di atas sheet. */
    fun handle(context: Context, theme: AppTheme): View {
        val view = View(context)
        val bg = GradientDrawable().apply {
            setColor(if (theme.dark) 1509949439 else 1076108090)
            cornerRadius = dp(context, 3).toFloat()
        }
        view.background = bg
        view.layoutParams = LinearLayout.LayoutParams(dp(context, 44), dp(context, 5)).apply {
            gravity = 1
            bottomMargin = dp(context, 10)
        }
        return view
    }

    /**
     * Wadah sheet. [topSheet] true = sudut atas membulat penuh (lembar menempel
     * ke bawah layar); false = kartu biasa dengan keempat sudut membulat.
     */
    fun box(context: Context, theme: AppTheme, topSheet: Boolean): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            if (topSheet) {
                val radius = dp(context, 26).toFloat()
                background = GradientDrawable().apply {
                    setColor(sheetFill(theme))
                    cornerRadii = floatArrayOf(radius, radius, radius, radius, 0f, 0f, 0f, 0f)
                    setStroke(dp(context, 1), sheetStroke(theme))
                }
            } else {
                background = CardDrawable(
                    sheetFill(theme), dp(context, 26).toFloat(),
                    dp(context, 1).toFloat(), sheetStroke(theme)
                )
            }
            setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 16))
            addView(handle(context, theme))
        }
    }

    fun title(context: Context, theme: AppTheme, text: String): TextView =
        titleInternal(context, theme, Lang.tr(context, text) ?: text)

    fun titleRaw(context: Context, theme: AppTheme, text: String): TextView =
        titleInternal(context, theme, text)

    private fun titleInternal(context: Context, theme: AppTheme, text: String): TextView {
        return TextView(context).apply {
            setText(text.uppercase(Locale.US))
            setTextColor(theme.textPrimary)
            textSize = 13.0f
            typeface = Typeface.create(Typeface.DEFAULT, 600, false)
            letterSpacing = 0.18f
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(context, 12)
            }
        }
    }

    /** Input satu baris; [initial] null/kosong berarti dibiarkan kosong. */
    fun input(context: Context, theme: AppTheme, hint: String, initial: String?): EditText {
        return EditText(context).apply {
            setHint(Lang.tr(context, hint))
            setHintTextColor(theme.textMuted)
            setTextColor(theme.textPrimary)
            textSize = 13.5f
            setSingleLine(true)
            inputType = 16385 // TYPE_CLASS_TEXT | TYPE_TEXT_FLAG_NO_SUGGESTIONS
            if (!initial.isNullOrEmpty()) {
                setText(initial)
                setSelection(text.length)
            }
            val fill = when {
                theme.isObsidianLime() -> -2145640426
                theme.dark -> 352321535
                else -> -2130706433
            }
            background = CardDrawable(
                fill, dp(context, 14).toFloat(),
                dp(context, 1).toFloat(), theme.inputStroke
            )
            minHeight = dp(context, 44)
            setPadding(dp(context, 14), dp(context, 10), dp(context, 14), dp(context, 10))
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(context, 8)
            }
        }
    }

    fun primaryButton(context: Context, theme: AppTheme, text: String): TextView {
        return TextView(context).apply {
            setText(Lang.tr(context, text))
            setTextColor(theme.onAccent)
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = 17
            setSingleLine(true)
            isClickable = true
            minHeight = dp(context, 44)
            setPadding(dp(context, 16), dp(context, 11), dp(context, 16), dp(context, 11))
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(theme.accent, theme.accentEnd)
            ).apply { cornerRadius = dp(context, 28).toFloat() }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(context, 4)
            }
        }
    }

    fun label(context: Context, theme: AppTheme, text: String): TextView {
        return TextView(context).apply {
            setText(Lang.tr(context, text))
            setTextColor(theme.textPrimary)
            textSize = 12.0f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(context, 2), 0, dp(context, 2), 0)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(context, 5)
            }
        }
    }

    /**
     * Tombol sekunder. [danger] true = gaya merah peringatan,
     * false = gaya netral mengikuti tema.
     */
    fun secondaryButton(context: Context, theme: AppTheme, text: String, danger: Boolean): TextView {
        return TextView(context).apply {
            setText(Lang.tr(context, text))
            textSize = 12.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = 17
            setSingleLine(true)
            isClickable = true
            isFocusable = true
            minHeight = dp(context, 42)
            setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10))
            if (danger) {
                val textColor = if (theme.dark) -219739 else -2349530
                val fill = if (theme.dark) 536375665 else 349972006
                val stroke = if (theme.dark) 1727833509 else 1507599910
                setTextColor(textColor)
                background = CardDrawable(
                    fill, dp(context, 21).toFloat(), dp(context, 1).toFloat(), stroke
                )
            } else {
                val fill = when {
                    theme.isObsidianLime() -> -2145640426
                    theme.dark -> 352321535
                    else -> -2130706433
                }
                setTextColor(theme.textPrimary)
                background = CardDrawable(
                    fill, dp(context, 21).toFloat(),
                    dp(context, 1).toFloat(), theme.inputStroke
                )
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(context, 8)
            }
        }
    }

    /** Baris tombol berjajar dengan lebar sama rata. */
    fun buttonRow(context: Context, vararg buttons: TextView): LinearLayout {
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(context, 8)
            }
            buttons.forEachIndexed { index, button ->
                button.layoutParams = LinearLayout.LayoutParams(0, -2, 1.0f).apply {
                    if (index > 0) leftMargin = dp(context, 8)
                }
                addView(button)
            }
        }
    }
}
