package app.budget.et

import androidx.compose.ui.graphics.Color
import app.budget.parser.Categories
import app.budget.parser.Category

/**
 * The colours a category can have, by the name that is saved. Never rename one.
 *
 * The first seven were checked for colour blindness in this order, and for contrast on the light and
 * dark cards. Changing a colour or the order means checking again.
 */
enum class Dye(val color: Color, val label: String) {
    BLUE(Color(0xFF5B8DEF), "Blue"),
    GREEN(Color(0xFF23A383), "Green"),
    PURPLE(Color(0xFF9178E6), "Purple"),
    GOLD(Color(0xFFB8901F), "Gold"),
    TEAL(Color(0xFF2A9FC2), "Teal"),
    ORANGE(Color(0xFFE07B3C), "Orange"),
    PINK(Color(0xFFDB6AA8), "Pink"),
    GREY(Color(0xFF8592AE), "Grey"),
    NONE(Color(0xFF8A968F), "None");

    companion object {
        fun named(name: String) = entries.find { it.name == name } ?: GREY
    }
}

/** A subcategory has the colour of its category. */
fun Categories.dyeOf(category: Category): Dye = Dye.named(of(parentOf(category) ?: category).color)
