package app.wakt.domain.model

/** Islamic Foundation Bangladesh publishes 18°/18° angles, the same as Karachi; kept distinct for labelling. */
enum class CalculationMethodPref(val label: String) {
    ISLAMIC_FOUNDATION_BANGLADESH("Islamic Foundation Bangladesh"),
    KARACHI("Karachi (UIS)"),
    MUSLIM_WORLD_LEAGUE("Muslim World League"),
}

enum class AsrMadhab(val label: String) { HANAFI("Hanafi"), SHAFI("Shafi'i") }

data class GeoPoint(val latitude: Double, val longitude: Double)
