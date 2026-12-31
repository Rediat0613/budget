package app.budget.et

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.budget.parser.Money
import java.util.Locale

/**
 * Whether amounts are covered, for opening the app where others can see the screen.
 *
 * Every amount on screen must be written by a function in this file, or it would not be covered.
 */
object Privacy {
    var isHidden by mutableStateOf(true)
}

private const val COVERED = "••••"

/** Without the currency, which every amount in the app shares. */
fun plain(santim: Long): String = if (Privacy.isHidden) COVERED else Money.format(santim).replace("ETB ", "")

/** To the nearest birr, for reading at a glance. */
fun whole(santim: Long): String =
    if (Privacy.isHidden) COVERED else plain(Math.floorDiv(santim + 50, 100L) * 100).removeSuffix(".00")

/** Leaves out empty cents, for amounts the user typed, such as budgets. */
fun round(santim: Long): String = plain(santim).removeSuffix(".00")

/** For small labels: 940, 7.0k, 28k, 1.2m. */
fun compact(santim: Long): String {
    if (Privacy.isHidden) return "•••"
    val birr = santim / 100
    return when {
        birr < 1_000 -> "$birr"
        birr < 9_950 -> String.format(Locale.ROOT, "%.1fk", birr / 1_000.0)
        birr < 999_500 -> "${Math.round(birr / 1_000.0)}k"
        else -> String.format(Locale.ROOT, "%.1fm", birr / 1_000_000.0)
    }
}

fun leftOf(spent: Long, limit: Long): String =
    if (spent > limit) "${whole(spent - limit)} over the ${whole(limit)} budget" else "${whole(limit - spent)} left of ${whole(limit)}"
