package com.infiniteascension.game

import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.ResourceRepository
import com.infiniteascension.core.domain.base.RoomStatus
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.progression.ProgressSnapshot
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.expedition.ExpeditionFlow
import com.infiniteascension.game.expedition.ExpeditionStep
import com.infiniteascension.game.expedition.ExpeditionViewModel
import com.infiniteascension.game.interior.RoomInteriorScreen
import com.infiniteascension.game.life.HeroLifeViewModel
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.Background
import com.infiniteascension.game.ui.BaseHud
import com.infiniteascension.game.ui.BaseWorldViewModel
import com.infiniteascension.game.ui.HeroActions
import com.infiniteascension.game.ui.HeroBook
import com.infiniteascension.game.ui.HeroManagementViewModel
import com.infiniteascension.game.ui.NavigationRail
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.world.BaseWorldView
import com.infiniteascension.game.world.HudRegions

class MainActivity : ComponentActivity() {
    private val heroViewModel: HeroManagementViewModel by viewModels {
        HeroManagementViewModel.factory(application as InfiniteAscensionApplication)
    }
    private val expeditionViewModel: ExpeditionViewModel by viewModels {
        ExpeditionViewModel.factory(application as InfiniteAscensionApplication)
    }
    private val worldViewModel: BaseWorldViewModel by viewModels {
        val game = application as InfiniteAscensionApplication
        BaseWorldViewModel.factory(
            { game.worldAssets }, game.playerRepository, game.playerStateSaver, game.interiorPositions
        )
    }

    private val heroLifeViewModel: HeroLifeViewModel by viewModels {
        HeroLifeViewModel.factory(application as InfiniteAscensionApplication)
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
                    worldModel = worldViewModel,
                    expeditionModel = expeditionViewModel,
                    lifeModel = heroLifeViewModel,
                    debugBuild = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveFullscreen()
        worldViewModel.resume()
        heroLifeViewModel.resume()
    }

    override fun onPause() {
        worldViewModel.pause()
        heroLifeViewModel.pause()
        super.onPause()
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
    worldModel: BaseWorldViewModel,
    expeditionModel: ExpeditionViewModel,
    lifeModel: HeroLifeViewModel,
    debugBuild: Boolean
) {
    val wallet by resourceRepository.observeWallet().collectAsState(initial = ResourceWallet.EMPTY)
    val rooms by baseRepository.observeRooms().collectAsState(initial = emptyList())
    val heroes by heroModel.roster.collectAsState()
    val heroDetails by heroModel.selected.collectAsState()
    val selectedHeroId by heroModel.selectedId.collectAsState()
    val gear by heroModel.gear.collectAsState()
    val floorRecords by expeditionModel.floorRecords.collectAsState()
    val expedition by expeditionModel.state.collectAsState()
    val covered = expedition.step != ExpeditionStep.CLOSED
    val heroActions = remember(heroModel) {
        HeroActions(
            heroModel::equip, heroModel::unequip, heroModel::rest, heroModel::move,
            heroModel::startTraining, heroModel::stopTraining
        )
    }
    val world by worldModel.state.collectAsState()
    var tab by rememberSaveable { mutableStateOf("BASE") }
    var masterOpen by rememberSaveable { mutableStateOf(false) }
    var devOpenRooms by rememberSaveable { mutableStateOf(false) }
    // Debug builds only, in memory only: lets locked rooms be tested. Nothing is stored.
    val gateRooms = remember(rooms, devOpenRooms) {
        if (debugBuild && devOpenRooms) rooms.map { it.copy(status = RoomStatus.ACTIVE) } else rooms
    }
    val regions = remember { HudRegions() }
    val selected = world.navigation.inspected
    val interior = world.navigation.interior
    val closePanels = {
        worldModel.back()
        masterOpen = false
    }

    BackHandler(enabled = selected != null || masterOpen, onBack = closePanels)

    // Heroes only live their lives while the base or a room is on screen.
    val baseVisible = tab == "BASE" && !covered
    LaunchedEffect(baseVisible) { lifeModel.setVisible(baseVisible) }
    var worldView by remember { mutableStateOf<BaseWorldView?>(null) }
    LaunchedEffect(worldView) {
        val view = worldView ?: return@LaunchedEffect
        lifeModel.actors.collect { view.setHeroes(it[HeroLocation.BASE_WORLD].orEmpty()) }
    }

    val assets = world.assets
    Box(modifier = Modifier.fillMaxSize().background(Background)) {
        if (assets != null) {
            // The world view stays composed under other screens, so nothing is reloaded or moved.
            AndroidView(
                factory = { context -> BaseWorldView(context, assets, regions).also { worldView = it } },
                update = { view ->
                    view.onBuildingTapped = { type ->
                        masterOpen = false
                        worldModel.tapBuilding(type, gateRooms)
                    }
                    view.onHeroTapped = {
                        closePanels()
                        heroModel.select(it)
                        tab = "HERO"
                    }
                    view.session = world.session
                    view.setActive(tab == "BASE" && interior == null)
                    view.update(gateRooms.associate { it.type to it.status }, selected)
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = if (world.loadFailed) "World assets could not be loaded." else "Loading base…",
                color = PrimaryText,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (assets != null && interior != null) {
            RoomInteriorScreen(
                assets = assets,
                type = interior,
                room = rooms.firstOrNull { it.type == interior },
                heroes = heroes,
                detail = heroDetails,
                wallet = wallet,
                session = world.interiorSession,
                gear = gear,
                actions = heroActions,
                covered = covered,
                heroActors = lifeModel.actors,
                onOpenExpeditions = expeditionModel::open,
                onSelectHero = heroModel::select,
                onBack = worldModel::back
            )
        } else {
            BaseHud(
                wallet = wallet,
                rooms = gateRooms,
                selected = selected,
                // Open the panel on the side away from the tapped building.
                panelOnLeft = assets != null && assets.manifest.buildings.any {
                    it.type == selected && it.pos.x > assets.manifest.center.x
                },
                masterOpen = masterOpen,
                onToggleMaster = {
                    val open = !masterOpen
                    closePanels()
                    masterOpen = open
                },
                onClosePanels = closePanels,
                heroes = heroes,
                regions = regions,
                onNavigate = { closePanels(); heroModel.clearSelection(); tab = it },
                assets = assets,
                progress = ProgressSnapshot(floorRecords.map { it.floorNumber }.toSet()),
                activeExpeditions =
                    if (heroes.orEmpty().any { it.activityState == HeroActivityState.EXPEDITION }) 1 else 0,
                devRoomsOpen = if (debugBuild) devOpenRooms else null,
                onToggleDevRooms = { devOpenRooms = !devOpenRooms }
            )
        }

        BackHandler(enabled = tab != "BASE") {
            if (tab == "HERO" && selectedHeroId != null) heroModel.clearSelection() else tab = "BASE"
        }
        if (tab != "BASE") {
            // Opaque overlay: the world view stays alive so its camera is preserved.
            Surface(modifier = Modifier.fillMaxSize(), color = Background) {
                Box(Modifier.fillMaxSize().padding(8.dp)) {
                    NavigationRail(
                        tab, { heroModel.clearSelection(); tab = it },
                        Modifier.align(Alignment.CenterStart).width(56.dp)
                    )
                    Box(Modifier.fillMaxSize().padding(start = 64.dp)) {
                        if (tab == "HERO" && assets != null) {
                            HeroBook(
                                assets, heroes, selectedHeroId, heroDetails, gear, heroActions,
                                onSelect = heroModel::select,
                                onCloseDetail = heroModel::clearSelection,
                                onClose = { tab = "BASE" }
                            )
                        } else {
                            Text(
                                if (tab == "DUNGEON") "Expeditions start at the reception desk inside the Lobby."
                                else "$tab is not available yet.",
                                color = PrimaryText, modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }
        }

        // Composed last: it covers the room and takes Back while open.
        if (assets != null && covered) {
            ExpeditionFlow(assets, expeditionModel, heroes, gear, heroActions)
        }
    }
}
