package app.smartvpn.data

/** The five themes. Each has a dark and a light palette; the colors live in ui/Palette.kt. */
enum class AppTheme(val label: String, val tagline: String) {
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
