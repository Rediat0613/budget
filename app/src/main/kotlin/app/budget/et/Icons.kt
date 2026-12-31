package app.budget.et

import androidx.annotation.DrawableRes

/** The icons a category can have, by the name that is saved. Never rename one. From Google's Material Symbols. */
val CATEGORY_ICONS: Map<String, Int> = linkedMapOf(
    "grocery" to R.drawable.cat_grocery,
    "bakery_dining" to R.drawable.cat_bakery_dining,
    "restaurant" to R.drawable.cat_restaurant,
    "local_cafe" to R.drawable.cat_local_cafe,
    "local_bar" to R.drawable.cat_local_bar,
    "directions_bus" to R.drawable.cat_directions_bus,
    "local_taxi" to R.drawable.cat_local_taxi,
    "directions_car" to R.drawable.cat_directions_car,
    "two_wheeler" to R.drawable.cat_two_wheeler,
    "local_gas_station" to R.drawable.cat_local_gas_station,
    "flight" to R.drawable.cat_flight,
    "hotel" to R.drawable.cat_hotel,
    "home" to R.drawable.cat_home,
    "build" to R.drawable.cat_build,
    "bolt" to R.drawable.cat_bolt,
    "water_drop" to R.drawable.cat_water_drop,
    "wifi" to R.drawable.cat_wifi,
    "tv" to R.drawable.cat_tv,
    "receipt_long" to R.drawable.cat_receipt_long,
    "smartphone" to R.drawable.cat_smartphone,
    "computer" to R.drawable.cat_computer,
    "shopping_bag" to R.drawable.cat_shopping_bag,
    "checkroom" to R.drawable.cat_checkroom,
    "content_cut" to R.drawable.cat_content_cut,
    "spa" to R.drawable.cat_spa,
    "medical_services" to R.drawable.cat_medical_services,
    "fitness_center" to R.drawable.cat_fitness_center,
    "school" to R.drawable.cat_school,
    "menu_book" to R.drawable.cat_menu_book,
    "work" to R.drawable.cat_work,
    "group" to R.drawable.cat_group,
    "send" to R.drawable.cat_send,
    "child_care" to R.drawable.cat_child_care,
    "pets" to R.drawable.cat_pets,
    "favorite" to R.drawable.cat_favorite,
    "redeem" to R.drawable.cat_redeem,
    "celebration" to R.drawable.cat_celebration,
    "church" to R.drawable.cat_church,
    "mosque" to R.drawable.cat_mosque,
    "movie" to R.drawable.cat_movie,
    "music_note" to R.drawable.cat_music_note,
    "sports_esports" to R.drawable.cat_sports_esports,
    "savings" to R.drawable.cat_savings,
    "payments" to R.drawable.cat_payments,
    "star" to R.drawable.cat_star,
    "category" to R.drawable.cat_category,
)

private val fixedIcons = mapOf(
    "add" to R.drawable.ic_add,
    "account_balance" to R.drawable.cat_account_balance,
    "question_mark" to R.drawable.cat_question_mark,
    "south_west" to R.drawable.cat_south_west,
    "sync_alt" to R.drawable.cat_sync_alt,
)

@DrawableRes
fun iconOf(name: String): Int = CATEGORY_ICONS[name] ?: fixedIcons[name] ?: R.drawable.cat_category
