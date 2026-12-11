package com.devsaged.lamma.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.devsaged.lamma.LammaApp
import com.devsaged.lamma.ui.home.HomeScreen
import com.devsaged.lamma.ui.players.PlayersScreen
import com.devsaged.lamma.ui.score.ScoreboardScreen
import com.devsaged.lamma.ui.settings.SettingsScreen
import com.devsaged.lamma.ui.setup.SessionSetupScreen
import com.devsaged.lamma.ui.stats.StatsScreen

object Routes {
    const val HOME = "home"
    const val SETUP = "setup/{gameKey}"
    const val SCOREBOARD = "scoreboard/{sessionId}"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val PLAYERS = "players"

    fun setup(gameKey: String) = "setup/$gameKey"
    fun scoreboard(sessionId: Long) = "scoreboard/$sessionId"
}

@Composable
fun LammaNavHost(app: LammaApp) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                app = app,
                onNewSession = { key -> nav.navigate(Routes.setup(key)) },
                onContinue = { id -> nav.navigate(Routes.scoreboard(id)) },
                onStats = { nav.navigate(Routes.STATS) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onPlayers = { nav.navigate(Routes.PLAYERS) },
            )
        }
        composable(
            Routes.SETUP,
            arguments = listOf(navArgument("gameKey") { type = NavType.StringType }),
        ) { entry ->
            SessionSetupScreen(
                app = app,
                gameKey = entry.arguments?.getString("gameKey") ?: "TRIX_NORMAL",
                onStart = { id ->
                    nav.navigate(Routes.scoreboard(id)) { popUpTo(Routes.HOME) }
                },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            Routes.SCOREBOARD,
            arguments = listOf(navArgument("sessionId") { type = NavType.LongType }),
        ) { entry ->
            ScoreboardScreen(
                app = app,
                sessionId = entry.arguments?.getLong("sessionId") ?: 0L,
                onBack = { nav.popBackStack() },
                onHome = { nav.popBackStack(Routes.HOME, inclusive = false) },
            )
        }
        composable(Routes.STATS) { StatsScreen(app = app, onBack = { nav.popBackStack() }) }
        composable(Routes.SETTINGS) { SettingsScreen(app = app, onBack = { nav.popBackStack() }) }
        composable(Routes.PLAYERS) { PlayersScreen(app = app, onBack = { nav.popBackStack() }) }
    }
}
