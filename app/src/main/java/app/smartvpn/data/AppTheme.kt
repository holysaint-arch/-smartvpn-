package app.smartvpn.data

/** The six themes. Each has a dark and a light palette; the colors live in ui/Palette.kt. */
enum class AppTheme(val label: String, val tagline: String) {
    SIGNAL("Signal", "Violet"),
    OBSIDIAN("Obsidian", "Smoked glass"),
    HANA("Hana", "Ember"),
    SHAPA("Shapa", "Abyss"),
    SARA("Sara", "Solar"),
    AYTAN("Aytan", "Eclipse"),
}

/** Light or dark. SYSTEM follows the phone's setting. */
enum class ThemeMode(val label: String) {
    SYSTEM("Follow phone"),
    LIGHT("Light"),
    DARK("Dark"),
}
