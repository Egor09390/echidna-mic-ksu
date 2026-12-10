package com.echidna.app.ui

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.echidna.app.ui.dashboard.DashboardScreen
import com.echidna.app.ui.dashboard.DashboardViewModel
import com.echidna.app.ui.diagnostics.DiagnosticsScreen
import com.echidna.app.ui.diagnostics.DiagnosticsViewModel
import com.echidna.app.ui.install.InstallEngineScreen
import com.echidna.app.ui.install.InstallEngineViewModel
import com.echidna.app.ui.settings.SettingsScreen
import com.echidna.app.ui.settings.SettingsViewModel
import com.echidna.app.ui.whitelist.WhitelistEditorScreen
import com.echidna.app.ui.whitelist.WhitelistEditorViewModel

fun androidx.navigation.NavGraphBuilder.AppNavGraph(navController: NavHostController) {
    composable(AppDestination.Dashboard.route) {
        val viewModel: DashboardViewModel = viewModel()
        DashboardScreen(
            viewModel = viewModel,
            onOpenInstall = { navController.navigate(AppDestination.InstallEngine.route) },
            onOpenWhitelist = { navController.navigate(AppDestination.WhitelistEditor.route) }
        )
    }
    composable(AppDestination.InstallEngine.route) {
        val viewModel: InstallEngineViewModel = viewModel()
        InstallEngineScreen(
            viewModel = viewModel,
            onClose = { navController.popBackStack() }
        )
    }
    composable(AppDestination.Diagnostics.route) {
        val viewModel: DiagnosticsViewModel = viewModel()
        DiagnosticsScreen(viewModel = viewModel)
    }
    composable(AppDestination.Settings.route) {
        val viewModel: SettingsViewModel = viewModel()
        SettingsScreen(
            viewModel = viewModel,
            onLaunchCompatibility = {},
            onLaunchWhitelist = {
                navController.navigate(AppDestination.WhitelistEditor.route)
            },
            onLaunchInstaller = {
                navController.navigate(AppDestination.InstallEngine.route)
            },
            onOpenAlerts = {},
            onRunSetupAgain = {},
            onOpenHelp = {},
            onOpenDiagnostics = {
                navController.navigate(AppDestination.Diagnostics.route)
            }
        )
    }
    composable(AppDestination.WhitelistEditor.route) {
        val viewModel: WhitelistEditorViewModel = viewModel()
        WhitelistEditorScreen(viewModel = viewModel)
    }
}
