package com.infiniteascension.game

import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.infiniteascension.core.application.repository.BaseRepository
import androidx.activity.viewModels
import com.infiniteascension.game.ui.HeroManagementViewModel
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.game.ui.HeroScreen
import com.infiniteascension.game.ui.NavigationRail
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.infiniteascension.core.application.repository.ResourceRepository
import com.infiniteascension.core.common.RoomId
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.resource.ResourceType
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.Background
import com.infiniteascension.game.ui.BaseHud
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.world.BaseWorldView
import com.infiniteascension.game.world.WorldAssets
import com.infiniteascension.game.world.placeHeroes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val heroViewModel: HeroManagementViewModel by viewModels {
        HeroManagementViewModel.factory((application as InfiniteAscensionApplication).heroRepository)
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyImmersiveFullscreen()
        val game = application as InfiniteAscensionApplication
        setContent {
            InfiniteAscensionTheme {
                InfiniteAscensionApp(
                    resourceRepository = game.resourceRepository,
                    baseRepository = game.baseRepository,
                    heroModel = heroViewModel,
                    loadWorldAssets = { game.worldAssets }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }
}

@Composable
private fun InfiniteAscensionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Accent,
            background = Background,
            surface = Panel,
            onBackground = PrimaryText,
            onSurface = PrimaryText
        ),
        content = content
    )
}

@Composable
private fun InfiniteAscensionApp(
    resourceRepository: ResourceRepository,
    baseRepository: BaseRepository,
    heroModel: HeroManagementViewModel,
    loadWorldAssets: () -> WorldAssets
) {
    val wallet by resourceRepository.observeWallet().collectAsState(initial = ResourceWallet.EMPTY)
    val rooms by baseRepository.observeRooms().collectAsState(initial = emptyList())
    val heroes by heroModel.roster.collectAsState()
    val heroDetails by heroModel.selected.collectAsState()
    var tab by rememberSaveable { mutableStateOf("BASE") }
    val loading by produceState<Result<WorldAssets>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { runCatching(loadWorldAssets) }
    }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    var masterOpen by rememberSaveable { mutableStateOf(false) }
    val selected = selectedName?.let { RoomType.valueOf(it) }
    val closePanels = {
        selectedName = null
        masterOpen = false
    }

    BackHandler(enabled = selected != null || masterOpen, onBack = closePanels)

    val assets = loading?.getOrNull()
    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        if (assets != null) {
            AndroidView(
                factory = { context -> BaseWorldView(context, assets) },
                update = { view ->
                    view.onBuildingTapped = { type ->
                        selectedName = type?.name
                        masterOpen = false
                    }
                    view.onHeroTapped = {
                        closePanels()
                        heroModel.select(it)
                        tab = "HERO"
                    }
                    view.update(rooms.associate { it.type to it.status }, selected, placeHeroes(heroes.orEmpty(), assets.manifest))
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = if (loading == null) "Loading base…" else "World assets could not be loaded.",
                color = PrimaryText,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        BaseHud(
            wallet = wallet,
            rooms = rooms,
            selected = selected,
            // Open the panel on the side away from the tapped building.
            panelOnLeft = assets != null && assets.manifest.buildings.any {
                it.type == selected && it.pos.x > assets.manifest.center.x
            },
            masterOpen = masterOpen,
            onToggleMaster = {
                masterOpen = !masterOpen
                selectedName = null
            },
            onClosePanels = closePanels,
            heroes = heroes,
            onNavigate = { closePanels(); tab = it }
        )

        BackHandler(enabled = tab != "BASE") { tab = "BASE" }
        if (tab != "BASE") {
            // Opaque overlay: the world view stays alive so its camera is preserved.
            Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                Box(Modifier.fillMaxSize().padding(8.dp)) {
                    NavigationRail(tab, { tab = it }, Modifier.align(Alignment.CenterStart).width(56.dp))
                    Box(Modifier.fillMaxSize().padding(start = 64.dp)) {
                        if (tab == "HERO") HeroScreen(heroes, heroDetails, heroModel::select)
                        else Text("$tab is not available yet.", color = PrimaryText, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
        }
    }
}
