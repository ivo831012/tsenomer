package bg.anastasov.tsenomer.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class PricePoint(val t: Long, val p: Double)

data class Product(
    val id: String,
    val url: String,
    val name: String,
    val store: String,
    val currency: String,
    val history: List<PricePoint>,
    val target: Double? = null,
    val addedAt: Long,
    val lastChecked: Long,
    val error: String? = null,
    val thumb: Long = 0              // when the small picture was saved; 0 = none
) {
    val price: Double get() = history.last().p

    /** The price before the most recent change, or null if it never changed. */
    val previous: Double? get() = if (history.size >= 2) history[history.size - 2].p else null

    val change: Double get() = previous?.let { price - it } ?: 0.0
    val changePct: Double get() = previous?.let { if (it > 0) (price - it) / it * 100 else 0.0 } ?: 0.0
    val lastChangeAt: Long get() = if (history.size >= 2) history.last().t else addedAt

    val minPrice: Double get() = history.minOf { it.p }
    val maxPrice: Double get() = history.maxOf { it.p }

    /** Drop from the highest price we have seen. */
    val dropFromMax: Double get() = maxPrice - price
    val isLowest: Boolean get() = history.size >= 2 && price <= minPrice

    val trend: Trend
        get() = when {
            change < -0.004 -> Trend.DOWN
            change > 0.004 -> Trend.UP
            else -> Trend.SAME
        }
}

enum class Trend { DOWN, UP, SAME }

data class Settings(
    val skin: String = "c",          // "c" = Спокоен, "b" = Етикет
    val mode: String = "auto",       // auto | light | dark
    val hours: Int = 3,
    val notifyDown: Boolean = true,
    val notifyUp: Boolean = true,
    val minPercent: Int = 0,
    val askedNotif: Boolean = false
)

object Fmt {
    private val sym = DecimalFormatSymbols(Locale("bg")).apply { decimalSeparator = ','; groupingSeparator = ' ' }
    private val two = DecimalFormat("#,##0.00", sym)
    private val zero = DecimalFormat("#,##0", sym)

    fun symbol(cur: String): String = when (cur.uppercase()) {
        "EUR", "" -> "€"
        "BGN" -> "лв."
        "USD" -> "$"
        "GBP" -> "£"
        "RON" -> "lei"
        "PLN" -> "zł"
        "CZK" -> "Kč"
        else -> cur.uppercase()
    }

    fun price(v: Double, cur: String): String = two.format(v) + " " + symbol(cur)

    /** Short form for big hero numbers: drops ",00". */
    fun priceShort(v: Double, cur: String): String {
        val r = (v * 100).roundToInt()
        return (if (r % 100 == 0) zero.format(v) else two.format(v)) + " " + symbol(cur)
    }

    fun money(v: Double, cur: String): String {
        val a = abs(v)
        val r = (a * 100).roundToInt()
        return (if (r % 100 == 0 || a >= 100) zero.format(a.roundToInt()) else two.format(a)) + " " + symbol(cur)
    }

    fun pct(v: Double): String = "${abs(v).roundToInt()}%"

    fun delta(p: Product): String = when (p.trend) {
        Trend.DOWN -> "↓ ${money(p.change, p.currency)} · ${pct(p.changePct)}"
        Trend.UP -> "↑ ${money(p.change, p.currency)} · ${pct(p.changePct)}"
        Trend.SAME -> "без промяна"
    }

    fun signedPct(p: Product): String = when (p.trend) {
        Trend.DOWN -> "−${pct(p.changePct)}"
        Trend.UP -> "+${pct(p.changePct)}"
        Trend.SAME -> "0%"
    }

    fun ago(t: Long, now: Long = System.currentTimeMillis()): String {
        val m = (now - t) / 60000
        return when {
            m < 1 -> "току-що"
            m < 60 -> "преди $m мин"
            m < 60 * 24 -> "преди ${m / 60} ч"
            m < 60 * 48 -> "вчера"
            m < 60 * 24 * 30 -> "преди ${m / (60 * 24)} дни"
            else -> java.text.SimpleDateFormat("d.MM.yyyy", Locale("bg")).format(java.util.Date(t))
        }
    }

    fun date(t: Long): String = java.text.SimpleDateFormat("d MMM yyyy", Locale("bg")).format(java.util.Date(t))
    fun dateTime(t: Long): String = java.text.SimpleDateFormat("d MMM, HH:mm", Locale("bg")).format(java.util.Date(t))

    fun products(n: Int): String = if (n == 1) "1 продукт" else "$n продукта"
}
