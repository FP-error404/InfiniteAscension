package com.infiniteascension.game.interior

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PanelRaised
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.hudRegion
import com.infiniteascension.game.world.HotspotDef
import com.infiniteascension.game.world.HudRegions
import com.infiniteascension.game.world.WorldAssets
import java.util.Locale

private val UiSaver = listSaver<InteriorUiState, String>(
    save = { listOf(it.rosterOpen.toString(), it.dialog?.name.orEmpty(), it.heroId.orEmpty()) },
    restore = { saved ->
        InteriorUiState(
            rosterOpen = saved[0].toBoolean(),
            dialog = HotspotKind.entries.firstOrNull { it.name == saved[1] },
            heroId = saved[2].ifEmpty { null }
        )
    }
)

/**
 * The inside of one building. The room fills the screen; the HUD is a Back button, a Roster
 * button and, only when something is in reach, an Interact button. Panels are overlays that
 * do not exist while closed.
 *
 * [heroes] is null while loading. [detail] is the Hero currently selected for details.
 */
@Composable
fun RoomInteriorScreen(
    assets: WorldAssets,
    type: RoomType,
    room: Room?,
    heroes: List<Hero>?,
    detail: Hero?,
    wallet: ResourceWallet,
    session: PlayerSession?,
    onSelectHero: (String) -> Unit,
    onBack: () -> Unit
) {
    var ui by rememberSaveable(type, stateSaver = UiSaver) { mutableStateOf(InteriorUiState()) }
    var target by remember(type) { mutableStateOf<HotspotDef?>(null) }
    val regions = remember { HudRegions() }
    val actors = remember(assets, type, heroes) {
        placeInside(type, heroes.orEmpty(), assets.manifest.interiors.getValue(type))
    }
    val openHero: (String) -> Unit = {
        ui = ui.selectHero(it)
        onSelectHero(it)
    }

    BackHandler {
        val previous = ui.back()
        if (previous == null) {
            onBack()
        } else {
            ui = previous
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context -> RoomInteriorView(context, assets, regions) },
            update = { view ->
                view.onHeroTapped = openHero
                view.onTargetChanged = { target = it }
                view.onInteract = { ui = ui.interact(target?.kind) }
                view.show(type, actors, session, ui.modal)
            },
            modifier = Modifier.fillMaxSize()
        )
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .padding(6.dp)
        ) {
            val panelWidth = (maxWidth * 0.42f).coerceIn(180.dp, 280.dp)
            TitleBar(type, room, onBack, Modifier.align(Alignment.TopStart).hudRegion(regions, "title"))
            GameButton(
                label = "ROSTER (${heroes?.size ?: "…"})",
                modifier = Modifier.align(Alignment.TopEnd).hudRegion(regions, "roster-button"),
                onClick = { ui = ui.toggleRoster() }
            )

            val inReach = target
            if (inReach != null && !ui.modal) {
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).hudRegion(regions, "interact"),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(color = Panel.copy(alpha = 0.85f), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            inReach.kind.title,
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            color = PrimaryText,
                            fontSize = 11.sp
                        )
                    }
                    GameButton(
                        label = "INTERACT",
                        modifier = Modifier.widthIn(min = 112.dp),
                        height = 56,
                        onClick = { ui = ui.interact(inReach.kind) }
                    )
                }
            }

            if (ui.modal) {
                // Dialogs open away from the player; the roster stays by its button.
                val left = ui.dialog != null && session != null && session.x > assets.manifest.center.x
                val place = Modifier
                    .align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(top = 52.dp)
                    .width(panelWidth)
                    .hudRegion(regions, "panel")
                val dialog = ui.dialog
                val heroId = ui.heroId
                when {
                    heroId != null -> HeroPanel(heroId, detail, place, onBack = { ui = ui.copy(heroId = null) }) {
                        ui = ui.close()
                    }
                    dialog != null -> InteractionPanel(dialog, room, heroes, wallet, place, openHero) {
                        ui = ui.close()
                    }
                    else -> RosterPanel(heroes, place, openHero) { ui = ui.close() }
                }
            }
        }
    }
}

@Composable
private fun TitleBar(type: RoomType, room: Room?, onBack: () -> Unit, modifier: Modifier) {
    Surface(modifier = modifier, color = Panel.copy(alpha = 0.85f), shape = RoundedCornerShape(8.dp)) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameButton("BACK", Modifier, onClick = onBack)
            Column(Modifier.padding(end = 8.dp)) {
                Text(type.name, color = PrimaryText, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text(
                    if (room == null) "Loading room…"
                    else "Level %02d, %s".format(Locale.US, room.level, room.status.name.lowercase(Locale.US)),
                    color = Accent,
                    fontSize = 9.sp
                )
            }
        }
    }
}

/** A button large enough for a thumb. */
@Composable
internal fun GameButton(
    label: String,
    modifier: Modifier,
    height: Int = 44,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.heightIn(min = height.dp).clickable(onClick = onClick),
        color = PanelRaised.copy(alpha = 0.94f),
        contentColor = Color.White,
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(Modifier.heightIn(min = height.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(label, color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
