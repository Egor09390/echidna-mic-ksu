package com.echidna.app.ui

data class AppDestination(
    val route: String,
    val label: String,
    val rendersOwnTitle: Boolean = false,
) {
    companion object {
        val Dashboard = AppDestination("dashboard", "Mic")
        val PresetManager = AppDestination("presets", "Presets", rendersOwnTitle = true)
        val EffectsEditor = AppDestination("effects", "Effects", rendersOwnTitle = true)
        val Alerts = AppDestination("alerts", "Alerts", rendersOwnTitle = true)
        val Diagnostics = AppDestination("diagnostics", "Diagnostics", rendersOwnTitle = true)
        val Settings = AppDestination("settings", "Settings", rendersOwnTitle = true)
        val CompatibilityWizard = AppDestination("compatibility", "Compatibility", rendersOwnTitle = true)
        val WhitelistEditor = AppDestination("whitelist", "Whitelist", rendersOwnTitle = true)
        val InstallEngine = AppDestination("install", "Install engine", rendersOwnTitle = true)
        val Lab = AppDestination("lab", "Lab", rendersOwnTitle = true)
        val Onboarding = AppDestination("onboarding", "Setup")
        val Help = AppDestination("help", "Help")

        val bottomDestinations = listOf(Dashboard, Settings)

        val allDestinations = listOf(
            Dashboard, PresetManager, EffectsEditor, Alerts, Diagnostics, Settings,
            CompatibilityWizard, WhitelistEditor, InstallEngine, Lab, Onboarding, Help,
        )

        fun topBarTitle(route: String?): String? {
            val destination = allDestinations.firstOrNull { it.route == route } ?: return "Echidna Mic"
            return if (destination.rendersOwnTitle) null else destination.label
        }
    }
}
