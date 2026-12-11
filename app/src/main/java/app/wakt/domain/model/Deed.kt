package app.wakt.domain.model

/**
 * XP-earning categories. [dailyCap] is the most units per day that earn XP; further logs are
 * still recorded (they count for the heatmap and streaks) but earn nothing.
 */
enum class DeedCategory(val code: Int, val xpPerUnit: Int, val dailyCap: Int) {
    SUNNAH_RAWATIB(code = 1, xpPerUnit = 40, dailyCap = 5),   // one per fard
    TAHAJJUD_WITR(code = 2, xpPerUnit = 80, dailyCap = 1),
    QURAN_PAGE(code = 3, xpPerUnit = 20, dailyCap = 10),      // unit = page
    ADHKAR(code = 4, xpPerUnit = 30, dailyCap = 2),           // morning + evening
    SADAQAH(code = 5, xpPerUnit = 60, dailyCap = 1),
    VOLUNTARY_FAST(code = 6, xpPerUnit = 150, dailyCap = 1),
    CUSTOM(code = 7, xpPerUnit = 25, dailyCap = 3),
    /** A deed ticked on the Today card (Eid prayer, takbir, Duha…); the label holds its DayDeed key. */
    DAY_DEED(code = 8, xpPerUnit = 40, dailyCap = 4);

    /** Logged from the Deeds screen and sheet; day deeds come only from the Today card. */
    val manual: Boolean get() = this != DAY_DEED

    companion object {
        fun fromCode(code: Int): DeedCategory = entries.first { it.code == code }
    }
}

data class DeedEntry(val category: DeedCategory, val quantity: Int = 1) {
    init { require(quantity > 0) { "quantity must be positive" } }
}
