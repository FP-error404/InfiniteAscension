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
import com.infiniteascension.core.application.repository.HeroRepository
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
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
                    heroRepository = game.heroRepository,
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
    heroRepository: HeroRepository,
    loadWorldAssets: () -> WorldAssets
) {
    val wallet by resourceRepository.observeWallet().collectAsState(initial = ResourceWallet.EMPTY)
    val rooms by baseRepository.observeRooms().collectAsState(initial = emptyList())
    val heroFlow = remember(heroRepository) { heroRepository.observeAll() }
    val heroes by heroFlow.collectAsState<List<Hero>, List<Hero>?>(initial = null)
    var tab by rememberSaveable { mutableStateOf("BASE") }
    var heroId by rememberSaveable { mutableStateOf<String?>(null) }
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

    // Development starter save. The economy values remain provisional until game balancing is approved.
    LaunchedEffect(resourceRepository, baseRepository) {
        withContext(Dispatchers.IO) {
            if (resourceRepository.isEmpty()) {
                resourceRepository.save(
                    ResourceWallet.of(
                        mapOf(
                            ResourceType.GOLD to 12_500L,
                            ResourceType.CRYSTAL to 250L,
                            ResourceType.SUMMON_TICKET to 3L
                        )
                    )
                )
            }
            if (baseRepository.count() == 0) {
                baseRepository.saveAll(
                    RoomType.entries.map { type ->
                        Room(
                            id = RoomId("room-${type.name.lowercase(Locale.ROOT)}"),
                            type = type,
                            level = 1,
                            capacity = 0,
                            status = if (type == RoomType.LOBBY) RoomStatus.ACTIVE else RoomStatus.LOCKED,
                            occupantCount = 0
                        )
                    }
                )
            }
        }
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
                    view.update(rooms.associate { it.type to it.status }, selected)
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
                        if (tab == "HERO") HeroScreen(heroes, heroId) { heroId = it }
                        else Text("$tab is not available yet.", color = PrimaryText, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }
        }
    }
}
