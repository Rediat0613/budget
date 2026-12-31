package app.budget.parser

import java.math.BigDecimal
import java.math.RoundingMode

/** Amounts are whole santim (1 birr = 100 santim), so sums never pick up rounding errors. */
object Money {
    fun parseSantim(text: String): Long? {
        val digits = text.replace(",", "").trim().trimEnd('.')
        if (!NUMBER.matches(digits)) return null
        return BigDecimal(digits).setScale(2, RoundingMode.HALF_UP).movePointRight(2).toLong()
    }

    fun format(santim: Long): String {
        val sign = if (santim < 0) "-" else ""
        val value = Math.abs(santim)
        val birr = (value / 100).toString().reversed().chunked(3).joinToString(",").reversed()
        return "${sign}ETB $birr.${(value % 100).toString().padStart(2, '0')}"
    }

    private val NUMBER = Regex("""\d{1,13}(\.\d+)?""")
}
