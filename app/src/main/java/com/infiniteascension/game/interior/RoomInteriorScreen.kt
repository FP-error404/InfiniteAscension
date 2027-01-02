package com.infiniteascension.game.interior

import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.infiniteascension.core.application.player.PlayerSession
import com.infiniteascension.core.domain.base.Room
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.resource.ResourceWallet
import com.infiniteascension.game.ui.Accent
import com.infiniteascension.game.ui.HeroActions
import com.infiniteascension.game.ui.HeroBook
import com.infiniteascension.game.ui.HeroGear
import com.infiniteascension.game.ui.Muted
import com.infiniteascension.game.ui.Panel
import com.infiniteascension.game.ui.PanelRaised
import com.infiniteascension.game.ui.PrimaryText
import com.infiniteascension.game.ui.hudRegion
import com.infiniteascension.game.world.HotspotDef
import com.infiniteascension.game.world.HudRegions
import com.infiniteascension.game.world.WorldAssets
import com.infiniteascension.game.world.WorldHeroActor
import kotlinx.coroutines.flow.StateFlow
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
 * do not exist while closed. The reception desk leaves the room for the mission screens,
 * and the roster and Hero details are full screens.
 *
 * [heroes] is null while loading. [detail] is the Hero currently selected for details.
 * [covered] is true while another screen is on top, which stops walking and Back handling.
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
    gear: HeroGear,
    actions: HeroActions,
    covered: Boolean,
    heroActors: StateFlow<Map<HeroLocation, List<WorldHeroActor>>>,
    onOpenExpeditions: () -> Unit,
    onSelectHero: (String) -> Unit,
    onBack: () -> Unit
) {
    var ui by rememberSaveable(type, stateSaver = UiSaver) { mutableStateOf(InteriorUiState()) }
    var target by remember(type) { mutableStateOf<HotspotDef?>(null) }
    val regions = remember { HudRegions() }
    var roomView by remember { mutableStateOf<RoomInteriorView?>(null) }
    // Pushed straight to the view: a walking Hero recomposes nothing.
    LaunchedEffect(roomView, type) {
        val view = roomView ?: return@LaunchedEffect
        heroActors.collect { view.setHeroes(it[HeroLocation.of(type)].orEmpty()) }
    }
    val openHero: (String) -> Unit = {
        ui = ui.selectHero(it)
        onSelectHero(it)
    }

    val interact: (HotspotKind?) -> Unit = { kind ->
        if (kind == HotspotKind.RECEPTION && !ui.modal) onOpenExpeditions() else ui = ui.interact(kind)
    }

    BackHandler(enabled = !covered) {
        val previous = ui.back()
        if (previous == null) {
            onBack()
        } else {
            ui = previous
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context -> RoomInteriorView(context, assets, regions).also { roomView = it } },
            update = { view ->
                view.onHeroTapped = openHero
                view.onTargetChanged = { target = it }
                view.onInteract = { interact(target?.kind) }
                view.show(type, session, ui.modal || covered)
                // A full screen on top: do not keep animating a room nobody can see.
                val hidden = covered || ui.rosterOpen || ui.heroId != null
                view.visibility = if (hidden) View.INVISIBLE else View.VISIBLE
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
                        onClick = { interact(inReach.kind) }
                    )
                }
            }

            val dialog = ui.dialog
            if (dialog != null && ui.heroId == null && !ui.rosterOpen) {
                // Dialogs open away from the player.
                val left = session != null && session.x > assets.manifest.center.x
                val place = Modifier
                    .align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(top = 52.dp)
                    .width(panelWidth)
                    .hudRegion(regions, "panel")
                InteractionPanel(dialog, room, heroes, wallet, gear, actions, place, openHero) { ui = ui.close() }
            }
        }
        if (ui.rosterOpen || ui.heroId != null) {
            HeroBook(
                assets, heroes, ui.heroId, detail, gear, actions,
                onSelect = openHero,
                onCloseDetail = { ui = ui.back() ?: ui.close() },
                onClose = { ui = ui.close() }
            )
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

/** A button large enough for a thumb. It shrinks while pressed; a disabled one is dimmed. */
@Composable
internal fun GameButton(
    label: String,
    modifier: Modifier,
    height: Int = 44,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Surface(
        modifier = modifier
            .heightIn(min = height.dp)
            .graphicsLayer {
                val scale = if (pressed) 0.94f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            ),
        color = if (pressed) Color(0xFF39304F) else PanelRaised.copy(alpha = if (enabled) 0.94f else 0.5f),
        contentColor = Color.White,
        shape = RoundedCornerShape(8.dp)
    ) {
        Box(Modifier.heightIn(min = height.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
            Text(
                label,
                color = if (enabled) Accent else Muted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
