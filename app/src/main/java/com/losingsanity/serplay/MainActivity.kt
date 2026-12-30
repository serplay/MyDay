package com.losingsanity.serplay

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.losingsanity.serplay.ui.components.Glide
import com.losingsanity.serplay.ui.components.bouncy
import com.losingsanity.serplay.ui.goals.GoalsScreen
import com.losingsanity.serplay.ui.goals.GoalsViewModel
import com.losingsanity.serplay.ui.home.HomeScreen
import com.losingsanity.serplay.ui.home.HomeViewModel
import com.losingsanity.serplay.ui.notes.NotesScreen
import com.losingsanity.serplay.ui.notes.NotesViewModel
import com.losingsanity.serplay.ui.profile.ProfileScreen
import com.losingsanity.serplay.ui.profile.ProfileViewModel
import com.losingsanity.serplay.ui.stats.StatsScreen
import com.losingsanity.serplay.ui.templates.EditorScreen
import com.losingsanity.serplay.ui.templates.EditorViewModel
import com.losingsanity.serplay.ui.templates.TemplatesScreen
import com.losingsanity.serplay.ui.theme.FaintLine
import com.losingsanity.serplay.ui.theme.Leaf
import com.losingsanity.serplay.ui.theme.MyDayTheme
import com.losingsanity.serplay.ui.tracker.TrackerListScreen
import com.losingsanity.serplay.ui.tracker.TrackerScreen
import com.losingsanity.serplay.ui.tracker.TrackerViewModel
import java.time.LocalDate
import kotlinx.serialization.Serializable

class MainActivity : ComponentActivity() {
    /** Tracker requested by a widget tap, until navigation has handled it. */
    private var requestedTracker by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        if (container.settings.darkTheme.value) setTheme(R.style.Theme_MyDay_Dark)
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) requestedTracker = trackerIn(intent)
        setContent { AppTheme { MyDayNavigation(requestedTracker) { requestedTracker = null } } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedTracker = trackerIn(intent)
    }

    private fun trackerIn(intent: Intent): Long? = intent.getLongExtra(EXTRA_TRACKER, 0).takeIf { it != 0L }

    companion object {
        private const val EXTRA_TRACKER = "tracker"

        fun open(context: Context, trackerId: Long): Intent = Intent(context, MainActivity::class.java)
            // Unique data keeps the pending intents of different widgets apart.
            .setData("myday://tracker/$trackerId".toUri())
            .putExtra(EXTRA_TRACKER, trackerId)
    }
}

/** App theme from settings, with matching system bars and start-up window. */
@Composable
fun ComponentActivity.AppTheme(content: @Composable () -> Unit) {
    val dark by container.settings.darkTheme.collectAsStateWithLifecycle()
    LaunchedEffect(dark) {
        // Follows the app's own setting, not the system's dark mode.
        val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        window.setBackgroundDrawableResource(if (dark) R.color.background_dark else R.color.background)
        if (Build.VERSION.SDK_INT >= 31) {
            splashScreen.setSplashScreenTheme(if (dark) R.style.Theme_MyDay_Dark else R.style.Theme_MyDay)
        }
    }
    MyDayTheme(dark, content)
}

@Serializable object HomeRoute
@Serializable object TrackersRoute
@Serializable object ProfileRoute
@Serializable object TemplatesRoute
@Serializable data class EditorRoute(val trackerId: Long = 0, val templateId: String? = null)
@Serializable data class TrackerRoute(val id: Long, val year: Int)
@Serializable data class StatsRoute(val id: Long, val year: Int)
@Serializable data class NotesRoute(val id: Long)
@Serializable data class GoalsRoute(val id: Long, val year: Int)

private fun NavHostController.openTab(route: Any) = navigate(route) {
    popUpTo<HomeRoute>()
    launchSingleTop = true
}

@Composable
private fun MyDayNavigation(requestedTracker: Long?, onHandled: () -> Unit) {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    val openTracker: (Long, Int) -> Unit = { id, year -> nav.navigate(TrackerRoute(id, year)) }

    Column {
        NavHost(
            nav,
            HomeRoute,
            Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars),
            enterTransition = { slideInHorizontally(tween(340, easing = Glide)) { it / 6 } + fadeIn(tween(200, delayMillis = 60)) },
            exitTransition = { fadeOut(tween(110)) },
            popEnterTransition = { slideInHorizontally(tween(340, easing = Glide)) { -it / 6 } + fadeIn(tween(200, delayMillis = 60)) },
            popExitTransition = { fadeOut(tween(110)) },
        ) {
            composable<HomeRoute> {
                HomeScreen(appViewModel { HomeViewModel(it) }, openTracker) { nav.navigate(TemplatesRoute) }
            }
            composable<TrackersRoute> {
                TrackerListScreen(appViewModel { HomeViewModel(it) }, openTracker) { nav.navigate(TemplatesRoute) }
            }
            composable<ProfileRoute> { ProfileScreen(appViewModel { ProfileViewModel(it) }) }
            composable<TemplatesRoute> {
                TemplatesScreen(back) { nav.navigate(EditorRoute(templateId = it)) }
            }
            composable<EditorRoute> { entry ->
                val route = entry.toRoute<EditorRoute>()
                val context = LocalContext.current
                EditorScreen(appViewModel { EditorViewModel(it, route.trackerId, route.templateId, context) }, back) { id ->
                    if (route.trackerId != 0L) nav.popBackStack()
                    else nav.navigate(TrackerRoute(id, LocalDate.now().year)) { popUpTo<HomeRoute>() }
                }
            }
            composable<TrackerRoute> { entry ->
                val route = entry.toRoute<TrackerRoute>()
                TrackerScreen(
                    appViewModel { TrackerViewModel(it, route.id, route.year) },
                    onBack = back,
                    onStats = { nav.navigate(StatsRoute(route.id, it)) },
                    onNotes = { nav.navigate(NotesRoute(route.id)) },
                    onGoals = { nav.navigate(GoalsRoute(route.id, it)) },
                    onEdit = { nav.navigate(EditorRoute(trackerId = route.id)) },
                )
            }
            composable<StatsRoute> { entry ->
                val route = entry.toRoute<StatsRoute>()
                StatsScreen(appViewModel { TrackerViewModel(it, route.id, route.year) }, back)
            }
            composable<NotesRoute> { entry ->
                NotesScreen(appViewModel { NotesViewModel(it, entry.toRoute<NotesRoute>().id) }, back)
            }
            composable<GoalsRoute> { entry ->
                val route = entry.toRoute<GoalsRoute>()
                GoalsScreen(appViewModel { GoalsViewModel(it, route.id, route.year) }, back)
            }
        }
        BottomBar(nav)
    }

    LaunchedEffect(requestedTracker) {
        if (requestedTracker != null) {
            nav.navigate(TrackerRoute(requestedTracker, LocalDate.now().year)) { popUpTo<HomeRoute>() }
            onHandled()
        }
    }
}

@Composable
private fun BottomBar(nav: NavHostController) {
    val entry by nav.currentBackStackEntryAsState()
    val home = entry?.destination?.hasRoute<HomeRoute>() ?: true
    val profile = entry?.destination?.hasRoute<ProfileRoute>() ?: false

    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        @Composable
        fun item(selected: Boolean, @DrawableRes icon: Int, @StringRes label: Int, route: Any) = NavigationBarItem(
            selected = selected,
            onClick = { nav.openTab(route) },
            icon = {
                val hop by animateFloatAsState(if (selected) 1.15f else 1f, bouncy(), label = "tab")
                androidx.compose.material3.Icon(
                    painterResource(icon), stringResource(label),
                    Modifier.graphicsLayer { scaleX = hop; scaleY = hop },
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Leaf,
                unselectedIconColor = FaintLine,
                indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            ),
        )
        item(home, R.drawable.ic_home, R.string.nav_home, HomeRoute)
        item(!home && !profile, R.drawable.ic_grid, R.string.nav_trackers, TrackersRoute)
        item(profile, R.drawable.ic_person, R.string.nav_profile, ProfileRoute)
    }
}
